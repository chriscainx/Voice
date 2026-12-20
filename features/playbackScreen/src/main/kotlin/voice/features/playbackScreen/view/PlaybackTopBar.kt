@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.playbackScreen.view

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.strings.R
import voice.core.ui.R as UiR

@Composable
internal fun PlaybackTopBar(
  showChapters: Boolean,
  showLyricsButton: Boolean,
  lyricsVisible: Boolean,
  onCloseClick: () -> Unit,
  onChaptersClick: () -> Unit,
  onToggleLyrics: () -> Unit,
  onBookActionsClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .windowInsetsPadding(
          WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        )
        .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    CloseButton(onClick = onCloseClick)
    Spacer(Modifier.weight(1F))
    if (showLyricsButton) {
      LyricsButton(active = lyricsVisible, onClick = onToggleLyrics)
    }
    if (showChapters) {
      ChaptersButton(onClick = onChaptersClick)
    }
    BookActionsButton(onClick = onBookActionsClick)
  }
}

@Composable
internal fun LyricsButton(
  active: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FilledTonalIconButton(
    onClick = onClick,
    modifier = modifier.testTag("lyrics"),
    shapes = IconButtonDefaults.shapes(),
    colors =
      if (active) {
        IconButtonDefaults.filledTonalIconButtonColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      } else {
        topBarButtonColors()
      },
  ) {
    Icon(
      painter = painterResource(UiR.drawable.ic_lyrics),
      contentDescription =
        stringResource(
          if (active) R.string.playback_lyrics_hide else R.string.playback_lyrics_show,
        ),
    )
  }
}

@Composable
internal fun ChaptersButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TopBarButton(
    icon = UiR.drawable.ic_view_list,
    contentDescription = stringResource(R.string.playback_chapters_title),
    onClick = onClick,
    modifier = modifier.testTag("chapters"),
  )
}

@Composable
internal fun BookActionsButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TopBarButton(
    icon = UiR.drawable.ic_more_vert,
    contentDescription = stringResource(R.string.common_action_more),
    onClick = onClick,
    modifier = modifier,
  )
}

@Composable
internal fun CloseButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TopBarButton(
    icon = UiR.drawable.ic_keyboard_arrow_down,
    contentDescription = stringResource(R.string.common_action_close),
    onClick = onClick,
    modifier = modifier.testTag("close"),
  )
}

@Composable
private fun TopBarButton(
  @DrawableRes icon: Int,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FilledTonalIconButton(
    onClick = onClick,
    modifier = modifier,
    shapes = IconButtonDefaults.shapes(),
    colors = topBarButtonColors(),
  ) {
    Icon(
      painter = painterResource(icon),
      contentDescription = contentDescription,
    )
  }
}

@Composable
private fun topBarButtonColors(): IconButtonColors =
  IconButtonDefaults.filledTonalIconButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9F),
  )
