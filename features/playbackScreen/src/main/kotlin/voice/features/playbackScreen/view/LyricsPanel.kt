package voice.features.playbackScreen.view

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import voice.core.strings.R as StringsR
import voice.features.playbackScreen.BookPlayViewState

private const val MANUAL_SCROLL_PAUSE_MS = 3_500L

@Composable
internal fun LyricsPanel(
  lyrics: BookPlayViewState.LyricsViewState,
  onLyricLineClick: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxSize().testTag("lyrics_panel"),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72F),
  ) {
    when (lyrics) {
      is BookPlayViewState.LyricsViewState.Synced -> {
        SyncedLyricsList(
          lyrics = lyrics,
          onLyricLineClick = onLyricLineClick,
        )
      }
      is BookPlayViewState.LyricsViewState.Unsynced -> {
        UnsyncedLyricsContent(text = lyrics.text)
      }
    }
  }
}

@Composable
private fun SyncedLyricsList(
  lyrics: BookPlayViewState.LyricsViewState.Synced,
  onLyricLineClick: (Long) -> Unit,
) {
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  var userDragging by remember { mutableStateOf(false) }
  var autoScrollPaused by remember { mutableStateOf(false) }

  LaunchedEffect(listState.interactionSource) {
    listState.interactionSource.interactions.collect { interaction ->
      when (interaction) {
        is DragInteraction.Start -> {
          userDragging = true
          autoScrollPaused = true
        }
        is DragInteraction.Stop,
        is DragInteraction.Cancel -> {
          userDragging = false
        }
      }
    }
  }

  LaunchedEffect(autoScrollPaused, userDragging) {
    if (autoScrollPaused && !userDragging) {
      // ux: pause auto-scroll briefly after manual scrolling so the listener can read ahead
      delay(MANUAL_SCROLL_PAUSE_MS)
      autoScrollPaused = false
    }
  }

  LaunchedEffect(lyrics.activeLineIndex, autoScrollPaused) {
    val active = lyrics.activeLineIndex
    if (!autoScrollPaused && active in lyrics.lines.indices) {
      val viewportHeight = listState.layoutInfo.viewportSize.height
      val scrollOffset = -(viewportHeight / 3)
      listState.animateScrollToItem(index = active, scrollOffset = scrollOffset)
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      itemsIndexed(
        items = lyrics.lines,
        key = { index, line -> "${index}_${line.timeMs}" },
      ) { index, line ->
        val isActive = index == lyrics.activeLineIndex
        Text(
          text = line.text,
          style =
            MaterialTheme.typography.bodyLarge.copy(
              fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
              lineHeight = 25.sp,
            ),
          color =
            if (isActive) {
              MaterialTheme.colorScheme.onSurface
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65F)
            },
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .clickable {
                autoScrollPaused = false
                onLyricLineClick(line.timeMs)
              }
              .padding(horizontal = 8.dp, vertical = 6.dp),
        )
      }
    }

    AnimatedVisibility(
      visible = autoScrollPaused && lyrics.activeLineIndex in lyrics.lines.indices,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
    ) {
      FilledTonalButton(
        onClick = {
          autoScrollPaused = false
          val active = lyrics.activeLineIndex
          if (active in lyrics.lines.indices) {
            scope.launch {
              val viewportHeight = listState.layoutInfo.viewportSize.height
              listState.animateScrollToItem(index = active, scrollOffset = -(viewportHeight / 3))
            }
          }
        },
      ) {
        Text(text = stringResource(StringsR.string.playback_lyrics_jump_to_current))
      }
    }
  }
}

@Composable
private fun UnsyncedLyricsContent(text: String) {
  Column(
    modifier =
      Modifier.fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 20.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
