package voice.core.lyrics

import java.nio.charset.Charset

internal object Id3LyricsDecoder {

  private const val ENCODING_ISO_8859_1 = 0
  private const val ENCODING_UTF_16 = 1
  private const val ENCODING_UTF_16_BE = 2
  private const val ENCODING_UTF_8 = 3
  private const val TIMESTAMP_FORMAT_MS = 2

  fun decodeUslt(data: ByteArray): String? {
    // format: USLT payload is [encoding:1][language:3][description\0][lyrics]
    if (data.size <= 4) return null
    val encoding = data[0].toInt() and 0xFF
    if (encoding !in ENCODING_ISO_8859_1..ENCODING_UTF_8) return null
    val descriptionEnd = findTerminator(data, start = 4, encoding = encoding) ?: return null
    val textStart = descriptionEnd + terminatorLength(encoding)
    if (textStart >= data.size) return null
    val decoded = decodeString(data, start = textStart, end = data.size, encoding = encoding)
    return decoded.trimEnd('\u0000').trim().takeIf { it.isNotEmpty() }
  }

  fun decodeSylt(data: ByteArray): Lyrics.Synced? {
    // format: SYLT payload is
    // [encoding:1][language:3][timestampFormat:1][contentType:1][desc\0][text\0 + uint32]*
    if (data.size <= 6) return null
    val encoding = data[0].toInt() and 0xFF
    if (encoding !in ENCODING_ISO_8859_1..ENCODING_UTF_8) return null
    val timestampFormat = data[4].toInt() and 0xFF
    if (timestampFormat != TIMESTAMP_FORMAT_MS) return null

    val descriptionEnd = findTerminator(data, start = 6, encoding = encoding) ?: return null
    var offset = descriptionEnd + terminatorLength(encoding)
    val termLen = terminatorLength(encoding)
    val lines = mutableListOf<Lyrics.Synced.Line>()

    while (offset < data.size) {
      val textEnd = findTerminator(data, start = offset, encoding = encoding) ?: break
      val timestampStart = textEnd + termLen
      if (timestampStart + 4 > data.size) break
      val timeMs = readUnsignedInt32Be(data, timestampStart)
      val text =
        decodeString(data, start = offset, end = textEnd, encoding = encoding)
          .replace("\r\n", "\n")
          .replace('\r', '\n')
          .trim()
      if (text.isNotEmpty()) {
        lines.add(Lyrics.Synced.Line(timeMs = timeMs, text = text))
      }
      offset = timestampStart + 4
    }

    if (lines.isEmpty()) return null
    return Lyrics.Synced(lines.sortedBy { it.timeMs })
  }

  private fun terminatorLength(encoding: Int): Int =
    when (encoding) {
      ENCODING_UTF_16,
      ENCODING_UTF_16_BE -> 2
      else -> 1
    }

  private fun findTerminator(
    data: ByteArray,
    start: Int,
    encoding: Int,
  ): Int? {
    if (terminatorLength(encoding) == 1) {
      for (i in start until data.size) {
        if (data[i].toInt() == 0) return i
      }
      return null
    }
    var i = start
    while (i + 1 < data.size) {
      if (data[i].toInt() == 0 && data[i + 1].toInt() == 0) return i
      i += 2
    }
    return null
  }

  private fun decodeString(
    data: ByteArray,
    start: Int,
    end: Int,
    encoding: Int,
  ): String {
    if (start >= end) return ""
    val length = end - start
    val text =
      when (encoding) {
        ENCODING_ISO_8859_1 -> String(data, start, length, Charsets.ISO_8859_1)
        ENCODING_UTF_16 -> decodeUtf16WithBom(data, start, length)
        ENCODING_UTF_16_BE -> String(data, start, length, Charsets.UTF_16BE)
        ENCODING_UTF_8 -> String(data, start, length, Charsets.UTF_8)
        else -> ""
      }
    return text.removePrefix("\uFEFF")
  }

  private fun decodeUtf16WithBom(
    data: ByteArray,
    start: Int,
    length: Int,
  ): String {
    if (length >= 2) {
      val b0 = data[start].toInt() and 0xFF
      val b1 = data[start + 1].toInt() and 0xFF
      val charset: Charset? =
        when {
          b0 == 0xFF && b1 == 0xFE -> Charsets.UTF_16LE
          b0 == 0xFE && b1 == 0xFF -> Charsets.UTF_16BE
          else -> null
        }
      if (charset != null) {
        return String(data, start + 2, length - 2, charset)
      }
    }
    return String(data, start, length, Charsets.UTF_16)
  }

  private fun readUnsignedInt32Be(
    data: ByteArray,
    offset: Int,
  ): Long {
    val b0 = (data[offset].toInt() and 0xFF).toLong() shl 24
    val b1 = (data[offset + 1].toInt() and 0xFF).toLong() shl 16
    val b2 = (data[offset + 2].toInt() and 0xFF).toLong() shl 8
    val b3 = (data[offset + 3].toInt() and 0xFF).toLong()
    return b0 or b1 or b2 or b3
  }
}
