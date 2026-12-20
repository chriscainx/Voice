package voice.core.lyrics

internal object LrcParser {

  // format: matches [mm:ss], [mm:ss.xx], [mm:ss.xxx], [mm:ss:xx], and [hh:mm:ss.xx]
  private val TIMESTAMP_REGEX = Regex("""\[(?:(\d{1,2}):)?(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
  private val OFFSET_REGEX =
    Regex("""^\[\s*offset\s*:\s*([+-]?\d+)\s*]$""", RegexOption.IGNORE_CASE)
  private val METADATA_TAG_REGEX = Regex("""^\[[a-zA-Z]+:.*]$""")

  fun parse(raw: String): Lyrics? {
    val normalized = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (normalized.isEmpty()) return null

    var offsetMs = 0L
    val syncedLines = mutableListOf<Lyrics.Synced.Line>()

    for (rawLine in normalized.lineSequence()) {
      val trimmed = rawLine.trim()
      if (trimmed.isEmpty()) continue

      val offsetMatch = OFFSET_REGEX.matchEntire(trimmed)
      if (offsetMatch != null) {
        offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
        continue
      }

      val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
      if (matches.isEmpty()) continue

      val text = TIMESTAMP_REGEX.replace(trimmed, "").trim()
      if (text.isEmpty()) continue

      for (match in matches) {
        val baseMs = parseTimestampMs(match) ?: continue
        // format: positive LRC offset advances lyrics (displays earlier)
        val adjustedMs = (baseMs - offsetMs).coerceAtLeast(0L)
        syncedLines.add(Lyrics.Synced.Line(timeMs = adjustedMs, text = text))
      }
    }

    if (syncedLines.isNotEmpty()) {
      return Lyrics.Synced(syncedLines.sortedBy { it.timeMs })
    }

    val plainText =
      normalized
        .lineSequence()
        .filterNot { METADATA_TAG_REGEX.matches(it.trim()) }
        .joinToString("\n")
        .trim()
    return plainText.takeIf { it.isNotEmpty() }?.let(Lyrics::Unsynced)
  }

  private fun parseTimestampMs(match: MatchResult): Long? {
    val hours = match.groupValues[1].takeIf { it.isNotEmpty() }?.toLongOrNull() ?: 0L
    val minutes = match.groupValues[2].toLongOrNull() ?: return null
    val seconds = match.groupValues[3].toLongOrNull() ?: return null
    val fractionRaw = match.groupValues[4]
    val millis =
      when (fractionRaw.length) {
        0 -> 0L
        1 -> (fractionRaw.toLongOrNull() ?: return null) * 100L
        2 -> (fractionRaw.toLongOrNull() ?: return null) * 10L
        else -> fractionRaw.take(3).toLongOrNull() ?: return null
      }
    return ((hours * 60L + minutes) * 60L + seconds) * 1000L + millis
  }
}
