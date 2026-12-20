package voice.core.lyrics

import androidx.media3.common.Metadata
import androidx.media3.extractor.metadata.id3.BinaryFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment

internal object LyricsMetadataParser {

  private val VORBIS_LYRICS_KEYS = setOf("LYRICS", "UNSYNCEDLYRICS")
  private val TEXT_FRAME_LYRICS_IDS = setOf("USLT", "©lyr", "LYRICS")

  fun extract(entries: List<Metadata.Entry>): Lyrics? {
    var syncedFromText: Lyrics.Synced? = null
    var unsyncedFallback: Lyrics.Unsynced? = null

    for (entry in entries) {
      when (entry) {
        is BinaryFrame -> {
          when (entry.id) {
            "SYLT" -> {
              val sylt = Id3LyricsDecoder.decodeSylt(entry.data)
              if (sylt != null) return sylt
            }
            "USLT" -> {
              val text = Id3LyricsDecoder.decodeUslt(entry.data)
              if (text != null) {
                when (val parsed = LrcParser.parse(text)) {
                  is Lyrics.Synced -> syncedFromText = syncedFromText ?: parsed
                  is Lyrics.Unsynced -> unsyncedFallback = unsyncedFallback ?: parsed
                  null -> {}
                }
              }
            }
          }
        }
        is VorbisComment -> {
          if (entry.key.uppercase() in VORBIS_LYRICS_KEYS) {
            when (val parsed = LrcParser.parse(entry.value)) {
              is Lyrics.Synced -> syncedFromText = syncedFromText ?: parsed
              is Lyrics.Unsynced -> unsyncedFallback = unsyncedFallback ?: parsed
              null -> {}
            }
          }
        }
        is TextInformationFrame -> {
          if (entry.id in TEXT_FRAME_LYRICS_IDS) {
            val raw = entry.values.joinToString("\n")
            when (val parsed = LrcParser.parse(raw)) {
              is Lyrics.Synced -> syncedFromText = syncedFromText ?: parsed
              is Lyrics.Unsynced -> unsyncedFallback = unsyncedFallback ?: parsed
              null -> {}
            }
          }
        }
      }
    }

    return syncedFromText ?: unsyncedFallback
  }
}
