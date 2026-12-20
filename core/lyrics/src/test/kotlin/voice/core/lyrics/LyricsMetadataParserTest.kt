package voice.core.lyrics

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.BinaryFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(UnstableApi::class)
class LyricsMetadataParserTest {

  @Test
  fun prefersSyltOverUsltLrc() {
    val usltBytes =
      ByteArrayOutputStream()
        .apply {
          write(3)
          write("zho".toByteArray(Charsets.ISO_8859_1))
          write(0)
          write("[00:01.00]From USLT".toByteArray(Charsets.UTF_8))
        }
        .toByteArray()

    val syltBytes =
      ByteArrayOutputStream()
        .apply {
          write(3)
          write("zho".toByteArray(Charsets.ISO_8859_1))
          write(2)
          write(1)
          write(0)
          write("From SYLT".toByteArray(Charsets.UTF_8))
          write(0)
          write(byteArrayOf(0, 0, 0x07, 0xD0.toByte()))
        }
        .toByteArray()

    val result =
      LyricsMetadataParser.extract(
        listOf(
          BinaryFrame("USLT", usltBytes),
          BinaryFrame("SYLT", syltBytes),
        ),
      )

    val synced = assertIs<Lyrics.Synced>(result)
    assertEquals(listOf(Lyrics.Synced.Line(2_000L, "From SYLT")), synced.lines)
  }

  @Test
  fun extractsSyncedLrcFromVorbisComment() {
    val result =
      LyricsMetadataParser.extract(
        listOf(
          VorbisComment("LYRICS", "[00:03.00]Vorbis synced line"),
        ),
      )

    val synced = assertIs<Lyrics.Synced>(result)
    assertEquals(listOf(Lyrics.Synced.Line(3_000L, "Vorbis synced line")), synced.lines)
  }
}
