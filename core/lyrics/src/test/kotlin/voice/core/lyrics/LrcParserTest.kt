package voice.core.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class LrcParserTest {

  @Test
  fun parseStandardAndMultiTimestampLrc() {
    val raw =
      """
      [ti:Episode 1]
      [ar:Host]
      [00:10.50][01:02.005]重复片段
      [00:02.25]开场白
      [01:05:00.10]超过一小时
      """
        .trimIndent()

    val parsed = assertIs<Lyrics.Synced>(LrcParser.parse(raw))
    assertEquals(
      listOf(
        Lyrics.Synced.Line(2_250L, "开场白"),
        Lyrics.Synced.Line(10_500L, "重复片段"),
        Lyrics.Synced.Line(62_005L, "重复片段"),
        Lyrics.Synced.Line(3_900_100L, "超过一小时"),
      ),
      parsed.lines,
    )
  }

  @Test
  fun parseAppliesOffset() {
    val raw =
      """
      [offset:500]
      [00:01.00]Line A
      [00:00.20]Line B
      """
        .trimIndent()

    val parsed = assertIs<Lyrics.Synced>(LrcParser.parse(raw))
    assertEquals(
      listOf(
        Lyrics.Synced.Line(0L, "Line B"),
        Lyrics.Synced.Line(500L, "Line A"),
      ),
      parsed.lines,
    )
  }

  @Test
  fun parseFallsBackToUnsyncedText() {
    val raw =
      """
      [ti:Title]
      First paragraph
      Second paragraph
      """
        .trimIndent()

    val parsed = assertIs<Lyrics.Unsynced>(LrcParser.parse(raw))
    assertEquals("First paragraph\nSecond paragraph", parsed.text)
  }

  @Test
  fun parseBlankReturnsNull() {
    assertNull(LrcParser.parse("   \n\t  "))
  }

  @Test
  fun activeLineIndexBinarySearch() {
    val lyrics =
      Lyrics.Synced(
        listOf(
          Lyrics.Synced.Line(1_000L, "A"),
          Lyrics.Synced.Line(5_000L, "B"),
          Lyrics.Synced.Line(10_000L, "C"),
        ),
      )

    assertEquals(-1, lyrics.activeLineIndex(0L))
    assertEquals(-1, lyrics.activeLineIndex(999L))
    assertEquals(0, lyrics.activeLineIndex(1_000L))
    assertEquals(0, lyrics.activeLineIndex(4_999L))
    assertEquals(1, lyrics.activeLineIndex(5_000L))
    assertEquals(2, lyrics.activeLineIndex(99_999L))
  }
}
