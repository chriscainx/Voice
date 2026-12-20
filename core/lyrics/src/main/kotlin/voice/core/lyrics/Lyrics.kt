package voice.core.lyrics

public sealed interface Lyrics {

  public data class Synced(val lines: List<Line>) : Lyrics {
    public data class Line(
      val timeMs: Long,
      val text: String,
    )

    public fun activeLineIndex(positionMs: Long): Int {
      if (lines.isEmpty() || positionMs < lines.first().timeMs) return -1
      var low = 0
      var high = lines.lastIndex
      var result = -1
      while (low <= high) {
        val mid = (low + high) ushr 1
        if (lines[mid].timeMs <= positionMs) {
          result = mid
          low = mid + 1
        } else {
          high = mid - 1
        }
      }
      return result
    }
  }

  public data class Unsynced(val text: String) : Lyrics
}
