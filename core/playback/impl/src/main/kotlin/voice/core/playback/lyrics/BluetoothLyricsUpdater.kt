package voice.core.playback.lyrics

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import voice.core.data.ChapterId
import voice.core.lyrics.Lyrics
import voice.core.lyrics.LyricsRepository
import voice.core.playback.BluetoothLyricsStore
import voice.core.playback.di.PlaybackScope
import voice.core.playback.player.ChapterMarkPlayer

@Inject
@SingleIn(PlaybackScope::class)
class BluetoothLyricsUpdater(
  private val context: Context,
  private val player: ChapterMarkPlayer,
  private val lyricsRepository: LyricsRepository,
  private val bluetoothLyricsStore: BluetoothLyricsStore,
  private val scope: CoroutineScope,
) {

  private val audioManager: AudioManager? =
    context.getSystemService(AudioManager::class.java)
  private val bluetoothConnected = MutableStateFlow(false)
  private val currentChapterId = MutableStateFlow<ChapterId?>(null)
  private val isPlaying = MutableStateFlow(false)

  private var syncJob: Job? = null
  private var observeJob: Job? = null
  private var started = false

  private val audioDeviceCallback =
    object : AudioDeviceCallback() {
      override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
        bluetoothConnected.value = isBluetoothOutputConnected()
      }

      override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
        bluetoothConnected.value = isBluetoothOutputConnected()
      }
    }

  private val playerListener =
    object : Player.Listener {
      override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
      ) {
        // platform: Clear lyric override on chapter transitions so head units cache the real
        // chapter title first before subsequent AVRCP 0x01 lyric updates arrive.
        player.setLyricTitleOverride(null)
        currentChapterId.value = player.currentChapterId()
      }

      override fun onIsPlayingChanged(playing: Boolean) {
        isPlaying.value = playing
        if (!playing) {
          player.setLyricTitleOverride(null)
        }
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
          isPlaying.value = false
          player.setLyricTitleOverride(null)
        }
      }
    }

  fun start() {
    if (started) return
    started = true
    bluetoothConnected.value = isBluetoothOutputConnected()
    currentChapterId.value = player.currentChapterId()
    isPlaying.value = player.isPlaying

    audioManager?.registerAudioDeviceCallback(
      audioDeviceCallback,
      Handler(Looper.getMainLooper()),
    )
    player.addListener(playerListener)

    observeJob =
      scope.launch {
        combine(
            bluetoothLyricsStore.data,
            bluetoothConnected,
            currentChapterId,
            isPlaying,
          ) { enabled, btConnected, chapterId, playing ->
            if (enabled && btConnected && playing) chapterId else null
          }
          .distinctUntilChanged()
          .collect { activeChapterId ->
            syncJob?.cancel()
            syncJob = null
            if (activeChapterId == null) {
              player.setLyricTitleOverride(null)
              return@collect
            }
            syncJob =
              scope.launch {
                val synced = lyricsRepository.lyrics(activeChapterId) as? Lyrics.Synced
                if (synced == null || synced.lines.isEmpty()) {
                  player.setLyricTitleOverride(null)
                  return@launch
                }
                while (isActive) {
                  val posMs = player.currentPositionInFileMs()
                  val index = synced.activeLineIndex(posMs)
                  val text = if (index >= 0) synced.lines[index].text else null
                  player.setLyricTitleOverride(text)
                  delay(POLL_INTERVAL_MS)
                }
              }
          }
      }
  }

  fun release() {
    if (!started) return
    started = false
    syncJob?.cancel()
    syncJob = null
    observeJob?.cancel()
    observeJob = null
    player.removeListener(playerListener)
    audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
    player.setLyricTitleOverride(null)
  }

  private fun isBluetoothOutputConnected(): Boolean {
    val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) ?: return false
    return devices.any { device ->
      when (device.type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> true
        else ->
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
              device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
              (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                device.type == AudioDeviceInfo.TYPE_BLE_BROADCAST))
      }
    }
  }

  private companion object {
    private const val POLL_INTERVAL_MS = 250L
  }
}
