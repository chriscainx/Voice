package voice.core.scanner

import androidx.media3.inspector.MetadataRetriever
import dev.zacsweers.metro.Inject
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import voice.core.common.comparator.NaturalOrderComparator
import voice.core.data.Chapter
import voice.core.data.ChapterId
import voice.core.data.isAudioFile
import voice.core.data.repo.ChapterRepo
import voice.core.data.repo.getOrPut
import voice.core.documentfile.CachedDocumentFile

// compat: Raise it when a fix in reading files should reach the files already in the library.
internal const val SCAN_VERSION = 2

internal data class ChapterParseResult(
  val chapters: List<Chapter>,
  val firstChapterMetadata: Metadata?,
)

@Inject
internal class ChapterParser(
  private val chapterRepo: ChapterRepo,
  private val mediaAnalyzer: MediaAnalyzer,
  private val sortChaptersByTrackStore: SortChaptersByTrackStore,
) {

  // perf: shared by the books scanned at once, since media3 doesn't read more files at once anyway
  private val parallelAnalyses = Semaphore(MetadataRetriever.DEFAULT_MAXIMUM_PARALLEL_RETRIEVALS)

  suspend fun parse(documentFile: CachedDocumentFile): ChapterParseResult = coroutineScope {
    val analyzedMetadata = ConcurrentHashMap<ChapterId, Metadata>()
    val audioFiles = documentFile.audioFilesInOrder()
    val sortByTrack = sortChaptersByTrackStore.data.first() && audioFiles.size > 1

    val indexedChapters =
      audioFiles
        .mapIndexed { index, file ->
          async {
            parallelAnalyses.withPermit {
              val id = ChapterId(file.uri)
              val chapter =
                chapterRepo.getOrPut(
                  id = id,
                  lastModified = Instant.fromEpochMilliseconds(file.lastModified),
                  fileSize = file.length,
                  scanVersion = SCAN_VERSION,
                ) {
                  val metaData = mediaAnalyzer.analyze(file) ?: return@getOrPut null
                  analyzedMetadata[id] = metaData
                  Chapter(
                    id = id,
                    duration = metaData.duration,
                    fileLastModified = Instant.fromEpochMilliseconds(file.lastModified),
                    name = metaData.title ?: metaData.fileName,
                    markData = metaData.chapters,
                    fileSize = file.length,
                    scanVersion = SCAN_VERSION,
                  )
                } ?: return@withPermit null
              if (sortByTrack && !analyzedMetadata.containsKey(id)) {
                mediaAnalyzer.analyze(file)?.let { analyzedMetadata[id] = it }
              }
              index to chapter
            }
          }
        }
        .awaitAll()
        .filterNotNull()

    val chapters =
      if (sortByTrack) {
        indexedChapters
          .sortedWith(
            compareBy<Pair<Int, Chapter>>(
              { (_, chapter) -> analyzedMetadata[chapter.id]?.trackNumber == null },
              { (_, chapter) -> analyzedMetadata[chapter.id]?.discNumber ?: 0 },
              { (_, chapter) -> analyzedMetadata[chapter.id]?.trackNumber ?: Int.MAX_VALUE },
              { (originalIndex, _) -> originalIndex },
            ),
          )
          .map { it.second }
      } else {
        indexedChapters.map { it.second }
      }

    ChapterParseResult(
      chapters = chapters,
      firstChapterMetadata = chapters.firstOrNull()?.let { analyzedMetadata[it.id] },
    )
  }
}

// platform: Cloud providers like Nextcloud put ids into their uris instead of the file names, so
// the uris can't give the order.
private fun CachedDocumentFile.audioFilesInOrder(): List<CachedDocumentFile> =
  when {
    isDirectory ->
      children
        .sortedWith(
          compareBy<CachedDocumentFile> { it.isFile }
            .thenBy(NaturalOrderComparator.stringComparator) { it.name.orEmpty() },
        )
        .flatMap { it.audioFilesInOrder() }
    isAudioFile() -> listOf(this)
    else -> emptyList()
  }
