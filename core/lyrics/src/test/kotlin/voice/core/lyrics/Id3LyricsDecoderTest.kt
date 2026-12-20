package voice.core.lyrics

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class Id3LyricsDecoderTest {

  @Test
  fun decodeUsltUtf8Chinese() {
    val payload =
      buildUslt(
        encoding = 3,
        language = "zho",
        description = "lyrics",
        text = "[00:01.50]你好世界\n[00:05.00]第二行",
      )
    assertEquals("[00:01.50]你好世界\n[00:05.00]第二行", Id3LyricsDecoder.decodeUslt(payload))
  }

  @Test
  fun decodeUsltUtf16WithBom() {
    val payload =
      buildUslt(
        encoding = 1,
        language = "eng",
        description = "",
        text = "Hello 歌词",
      )
    assertEquals("Hello 歌词", Id3LyricsDecoder.decodeUslt(payload))
  }

  @Test
  fun decodeUsltUtf16Be() {
    val payload =
      buildUslt(
        encoding = 2,
        language = "eng",
        description = "desc",
        text = "Big endian line",
      )
    assertEquals("Big endian line", Id3LyricsDecoder.decodeUslt(payload))
  }

  @Test
  fun decodeUsltIso88591() {
    val payload =
      buildUslt(
        encoding = 0,
        language = "eng",
        description = "",
        text = "Plain ASCII lyrics",
      )
    assertEquals("Plain ASCII lyrics", Id3LyricsDecoder.decodeUslt(payload))
  }

  @Test
  fun decodeSyltUtf8AndSortByTimestamp() {
    val payload =
      buildSylt(
        encoding = 3,
        timestampFormat = 2,
        entries = listOf(12_500L to "第二句", 1_200L to "第一句"),
      )
    val decoded = assertNotNull(Id3LyricsDecoder.decodeSylt(payload))
    assertEquals(
      listOf(
        Lyrics.Synced.Line(1_200L, "第一句"),
        Lyrics.Synced.Line(12_500L, "第二句"),
      ),
      decoded.lines,
    )
  }

  @Test
  fun decodeSyltUtf16WithBom() {
    val payload =
      buildSylt(
        encoding = 1,
        timestampFormat = 2,
        entries = listOf(0L to "Intro", 3_450L to "主讲人：大家好"),
      )
    val decoded = assertNotNull(Id3LyricsDecoder.decodeSylt(payload))
    assertEquals(
      listOf(
        Lyrics.Synced.Line(0L, "Intro"),
        Lyrics.Synced.Line(3_450L, "主讲人：大家好"),
      ),
      decoded.lines,
    )
  }

  @Test
  fun decodeSyltRejectsMpegFrameTimestampFormat() {
    val payload =
      buildSylt(
        encoding = 3,
        timestampFormat = 1,
        entries = listOf(100L to "Ignored"),
      )
    assertNull(Id3LyricsDecoder.decodeSylt(payload))
  }

  private fun buildUslt(
    encoding: Int,
    language: String,
    description: String,
    text: String,
  ): ByteArray {
    val out = ByteArrayOutputStream()
    out.write(encoding)
    out.write(language.toByteArray(Charsets.ISO_8859_1))
    writeEncoded(out, description, encoding, includeTerminator = true)
    writeEncoded(out, text, encoding, includeTerminator = false)
    return out.toByteArray()
  }

  private fun buildSylt(
    encoding: Int,
    timestampFormat: Int,
    entries: List<Pair<Long, String>>,
  ): ByteArray {
    val out = ByteArrayOutputStream()
    out.write(encoding)
    out.write("zho".toByteArray(Charsets.ISO_8859_1))
    out.write(timestampFormat)
    out.write(1)
    writeEncoded(out, "", encoding, includeTerminator = true)
    for ((timeMs, text) in entries) {
      writeEncoded(out, text, encoding, includeTerminator = true)
      out.write(((timeMs ushr 24) and 0xFF).toInt())
      out.write(((timeMs ushr 16) and 0xFF).toInt())
      out.write(((timeMs ushr 8) and 0xFF).toInt())
      out.write((timeMs and 0xFF).toInt())
    }
    return out.toByteArray()
  }

  private fun writeEncoded(
    out: ByteArrayOutputStream,
    text: String,
    encoding: Int,
    includeTerminator: Boolean,
  ) {
    when (encoding) {
      0 -> {
        out.write(text.toByteArray(Charsets.ISO_8859_1))
        if (includeTerminator) out.write(0)
      }
      1 -> {
        out.write(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))
        out.write(text.toByteArray(Charsets.UTF_16LE))
        if (includeTerminator) out.write(byteArrayOf(0, 0))
      }
      2 -> {
        out.write(text.toByteArray(Charsets.UTF_16BE))
        if (includeTerminator) out.write(byteArrayOf(0, 0))
      }
      3 -> {
        out.write(text.toByteArray(Charsets.UTF_8))
        if (includeTerminator) out.write(0)
      }
    }
  }
}
