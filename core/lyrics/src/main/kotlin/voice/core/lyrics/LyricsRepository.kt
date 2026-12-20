package voice.core.lyrics

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.inspector.MetadataRetriever
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import voice.core.common.DispatcherProvider
import voice.core.data.ChapterId
import voice.core.data.toUri
import voice.core.logging.api.Logger

public interface LyricsRepository {
  public suspend fun lyrics(chapterId: ChapterId): Lyrics?
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
public class Media3LyricsRepository(
  private val context: Context,
  private val dispatcherProvider: DispatcherProvider,
) : LyricsRepository {

  private val cacheMutex = Mutex()
  private val cache =
    object : LinkedHashMap<ChapterId, CachedLyrics>(MAX_CACHE_ENTRIES + 1, 0.75F, true) {
      override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<ChapterId, CachedLyrics>?,
      ): Boolean {
        return size > MAX_CACHE_ENTRIES
      }
    }

  override suspend fun lyrics(chapterId: ChapterId): Lyrics? {
    cacheMutex.withLock {
      cache[chapterId]?.let {
        return it.lyrics
      }
    }
    val extracted =
      withContext(dispatcherProvider.io) {
        extractFromUri(chapterId)
      }
    cacheMutex.withLock {
      cache[chapterId] = CachedLyrics(extracted)
    }
    return extracted
  }

  @OptIn(UnstableApi::class)
  private suspend fun extractFromUri(chapterId: ChapterId): Lyrics? {
    return try {
      val trackGroups =
        MetadataRetriever.Builder(context, MediaItem.fromUri(chapterId.toUri())).build().use {
          withTimeout(LYRICS_RETRIEVAL_TIMEOUT) {
            it.retrieveTrackGroups().await()
          }
        }
      val entries = mutableListOf<Metadata.Entry>()
      repeat(trackGroups.length) { groupIndex ->
        val trackGroup = trackGroups[groupIndex]
        if (trackGroup.type == C.TRACK_TYPE_AUDIO) {
          repeat(trackGroup.length) { formatIndex ->
            val metadata = trackGroup.getFormat(formatIndex).metadata ?: return@repeat
            repeat(metadata.length()) { entryIndex ->
              entries.add(metadata.get(entryIndex))
            }
          }
        }
      }
      LyricsMetadataParser.extract(entries)
    } catch (e: Exception) {
      if (e is CancellationException) currentCoroutineContext().ensureActive()
      Logger.w(e, "Error retrieving embedded lyrics")
      null
    }
  }

  private data class CachedLyrics(val lyrics: Lyrics?)

  private companion object {
    private const val MAX_CACHE_ENTRIES = 20
    private val LYRICS_RETRIEVAL_TIMEOUT = 15.seconds
  }
}
