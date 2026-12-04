package com.nardech.vdoplayer.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import com.nardech.vdoplayer.data.ControlsEdge
import com.nardech.vdoplayer.ui.controlsEdgeLabel
import androidx.media3.ui.PlayerView
import com.nardech.vdoplayer.R
import com.nardech.vdoplayer.data.AppSettings
import com.nardech.vdoplayer.data.DecoderPreference
import com.nardech.vdoplayer.data.VideoItem
import com.nardech.vdoplayer.logging.Diagnostics
import com.nardech.vdoplayer.logging.LogBus
import com.nardech.vdoplayer.logging.LogTag
import com.nardech.vdoplayer.playback.AudioCodecProbe
import com.nardech.vdoplayer.playback.AudioOutlook
import com.nardech.vdoplayer.playback.AudioPreflight
import com.nardech.vdoplayer.playback.AudioSilence
import com.nardech.vdoplayer.playback.PlaybackViewModel
import com.nardech.vdoplayer.playback.PlayerUiState
import com.nardech.vdoplayer.playback.SeekPreview
import com.nardech.vdoplayer.playback.SeekPreviewPolicy
import com.nardech.vdoplayer.playback.SeekPreviewSource
import com.nardech.vdoplayer.playback.SleepTimer
import com.nardech.vdoplayer.playback.SleepTimerPolicy
import com.nardech.vdoplayer.playback.UnsupportedAudio
import com.nardech.vdoplayer.playback.probeKey
import com.nardech.vdoplayer.ui.decoderChipLabel
import com.nardech.vdoplayer.ui.decoderPreferenceLabel
import com.nardech.vdoplayer.ui.folderLabel
import com.nardech.vdoplayer.util.Formatters
import com.nardech.vdoplayer.util.IntentHelpers
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AspectMode(@StringRes val labelRes: Int, val resizeMode: Int) {
    FIT(R.string.aspect_fit, AspectRatioFrameLayout.RESIZE_MODE_FIT),
    ZOOM(R.string.aspect_zoom, AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    STRETCH(R.string.aspect_stretch, AspectRatioFrameLayout.RESIZE_MODE_FILL),
    FIXED_WIDTH(R.string.aspect_width, AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH),
}

private enum class HudKind { BRIGHTNESS, VOLUME, SEEK }

private data class HudState(
    val kind: HudKind,
    val primary: String,
    val secondary: String,
    /** Frame grabbed for this seek position; only the seek HUD ever has one. */
    val preview: Bitmap? = null,
)

private val SPEED_PRESETS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)

/**
 * How far above the bottom edge a snackbar has to sit: the control bar is there, and
 * the stream panel is taller still. Both cover the video, and the player has no
 * Scaffold to lay the snackbar out against, so the offset is stated once here.
 */
private val CONTROL_BAR_CLEARANCE = 140.dp
/** The title bar's height plus a little: the clearance left when the bar moved to the top. */
private val HEADER_CLEARANCE = 88.dp
private val STREAM_PANEL_CLEARANCE = 300.dp

/**
 * What a file's own header says about its audio, read before the player opens it.
 *
 * The track's MIME types are kept rather than the codec name because both questions are
 * asked of them: which name to remember a rescue under — the first track, the one Media3
 * plays by default — and whether anything on this device can decode any track at all.
 */
private data class AudioAudit(
    val mimes: List<String>,
    val outlook: AudioOutlook,
) {
    val codec: String? get() = AudioSilence.codecKey(mimes.firstOrNull())

    /** The file nothing here can decode, or `null` when there is nothing to warn about. */
    val unsupported: UnsupportedAudio?
        get() = if (outlook == AudioOutlook.UNDECODABLE) {
            UnsupportedAudio(codec = codec.orEmpty())
        } else {
            null
        }
}

/**
 * Reads [this] file's audio header off the main thread — the one probe both decisions use.
 *
 * A file no decoder here can read is logged where it is found, which is the only place
 * that knows both the file and the verdict; the screen only decides when to say it.
 */
private suspend fun VideoItem.auditAudio(context: Context): AudioAudit =
    withContext(Dispatchers.IO) {
        val mimes = AudioCodecProbe.probeAudioMimes(context, uri, probeKey())
        AudioAudit(mimes = mimes, outlook = AudioPreflight.outlook(mimes)).also { audit ->
            audit.unsupported?.let { unsupported ->
                LogBus.w(
                    LogTag.DECODER,
                    "No decoder on this device reads the '${unsupported.codec}' audio of " +
                        "'$title'; it will play silently",
                )
            }
        }
    }

@Composable
fun PlayerScreen(
    playback: PlaybackViewModel,
    queue: List<VideoItem>,
    startIndex: Int,
    settings: AppSettings,
    snackbarHost: SnackbarHostState,
    resumePositions: Map<String, Long>,
    onSaveProgress: (VideoItem, Long, Long) -> Unit,
    onSetDecoderPreference: (DecoderPreference) -> Unit,
    onRememberAudioCodec: (String) -> Unit,
    onForgetAudioCodec: (String) -> Unit,
    onSetControlsEdge: (ControlsEdge) -> Unit,
    onClose: () -> Unit,
    /** Whether the activity sits in a picture-in-picture window right now. */
    inPip: Boolean = false,
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val configuration = LocalConfiguration.current
    val scope = rememberCoroutineScope()
    val state by playback.state.collectAsStateWithLifecycle()
    val controlsEdge = settings.controlsEdge

    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var aspectMode by remember { mutableStateOf(AspectMode.FIT) }
    // Where the picture sits after a pinch. IDLE is the fit the screen opens with, and a
    // pinch is anchored to the fingers rather than to the middle (see PlayerZoomPolicy), so
    // the detail between them is what grows.
    var zoomView by remember { mutableStateOf(PlayerZoomPolicy.IDLE) }
    // A pinch belongs to the frame it was taken on. Everything that leaves that frame
    // puts the picture back on the fit, so a zoom cannot outlive the screen it was made
    // on — and the log says so, because a reset nobody can see is a reset nobody can
    // tell from state that quietly survived.
    val resetZoom: () -> Unit = {
        if (zoomView != PlayerZoomPolicy.IDLE) {
            zoomView = PlayerZoomPolicy.IDLE
            LogBus.i(LogTag.UI, "Zoom reset to the fit")
        }
    }
    // The screen is left from the bar's close button or from Back, and both go through
    // here, so the reset is stated once instead of at each door.
    val closePlayer: () -> Unit = {
        resetZoom()
        onClose()
    }

    // PiP is a window the system scales the picture into, and it does not always start
    // from the button: the params ask for auto-enter, so pressing Home shrinks the video
    // on its own. Either way a magnified, panned frame would arrive in the small window
    // cropped, so the picture goes back to its fit as the window shrinks.
    LaunchedEffect(inPip) {
        if (inPip) resetZoom()
    }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showAspectDialog by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showEdgeDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    // The timer itself and the choice that set it, so the dialog can mark the row in use.
    var sleepTimer by remember { mutableStateOf(SleepTimerPolicy.OFF) }
    var sleepChoice by remember { mutableStateOf<Int?>(null) }
    // The file that was playing when "when this video ends" was picked; the timer belongs
    // to that file, not to whatever auto-advance moves on to.
    var sleepStartMediaId by remember { mutableStateOf<String?>(null) }
    var hud by remember { mutableStateOf<HudState?>(null) }
    // Media id whose no-sound hint was dismissed or acted on; a new video gets it again.
    var silentHintClosedFor by remember { mutableStateOf<String?>(null) }
    // Media id whose remembered codec already switched by itself, so the effect below
    // cannot fire twice, and the id whose automatic switch the session refused.
    var autoRescuedFor by remember { mutableStateOf<String?>(null) }
    var autoRescueRefusedFor by remember { mutableStateOf<String?>(null) }
    // Whether this screen already moved the audio decoder to FFmpeg. That choice lives in
    // the playback service and outlives an item, so every later file in the queue is
    // covered by it already: re-sending the command would only repeat the message.
    var audioSwitchedByApp by remember { mutableStateOf(false) }
    // The item whose audio no decoder on this device can read, decided from its own header
    // before the player opened the file, and the item whose warning the viewer closed.
    var unsupportedAudio by remember { mutableStateOf<UnsupportedAudio?>(null) }
    var unsupportedDismissedFor by remember { mutableStateOf<String?>(null) }
    // The item the player last moved to, which is how an arrival is told from the start.
    var arrivedMediaId by remember { mutableStateOf<String?>(null) }
    var scrubProgress by remember { mutableFloatStateOf(-1f) }
    var previewTarget by remember { mutableStateOf<Long?>(null) }
    // Held in a state object rather than a local, because the gesture and slider
    // callbacks are created once and must read the newest frame when they run.
    val previewFrame = remember { mutableStateOf<SeekPreview?>(null) }
    val previewSource = remember { SeekPreviewSource() }
    val previewMaxWidthPx = with(LocalDensity.current) { 220.dp.toPx() }.toInt()

    // Gesture callbacks run outside composition, so the HUD wording is resolved here.
    val brightnessLabel = stringResource(R.string.hud_brightness)
    val volumeLabel = stringResource(R.string.hud_volume)
    val doubleTapSeekLabel = stringResource(R.string.hud_double_tap_seek)
    val holdToSpeedLabel = stringResource(R.string.hud_hold_speed)
    val seekSeconds = (settings.seekStepMs / 1000L).toInt()
    val seekForwardLabel = stringResource(R.string.hud_seek_forward, seekSeconds)
    val seekBackwardLabel = stringResource(R.string.hud_seek_backward, seekSeconds)
    val speedBoostLabel = Formatters.speed(3f)
    val repeatOffLabel = stringResource(R.string.player_repeat_off)
    val repeatAllLabel = stringResource(R.string.player_repeat_all)
    val repeatOneLabel = stringResource(R.string.player_repeat_one)
    val repeatAnnounceFormat = stringResource(R.string.player_repeat_announce)
    // Resolved here, because the decoder chips are built inside a callback.
    val decoderChoices = DecoderPreference.entries
    val decoderChips = decoderChoices.map { decoderChipLabel(it) }
    val decoderAnnounceFormat = stringResource(R.string.player_decoder_switched)
    val decoderPendingFormat = stringResource(R.string.player_decoder_switched_pending)
    val autoRememberedFormat = stringResource(R.string.player_auto_ffmpeg_remembered)
    val autoRescuedFormat = stringResource(R.string.player_auto_ffmpeg_applied)
    val autoRescuedForget = stringResource(R.string.player_auto_ffmpeg_forget)
    val autoForgottenFormat = stringResource(R.string.player_auto_ffmpeg_forgotten)
    val audioSwitchedLabel = stringResource(R.string.player_audio_decoder_switched)
    val audioRefusedLabel = stringResource(R.string.player_audio_decoder_refused)
    val sleepSetMinutesFormat = stringResource(R.string.sleep_set_minutes)
    val sleepSetEndLabel = stringResource(R.string.sleep_set_end)
    val sleepSetOffLabel = stringResource(R.string.sleep_set_off)
    val sleepFiredLabel = stringResource(R.string.sleep_fired)
    // The stream panel's chips change the whole decoder pair, because "FFmpeg first"
    // in Settings means exactly that and is stored. Choosing on purpose is not the
    // same as rescuing one silent track, so those chips keep the full switch.
    val applyDecoderChoice: (DecoderPreference) -> Unit = { preference ->
        onSetDecoderPreference(preference)
        // The chips move both halves, so what the rescue knew about the audio decoder no
        // longer holds: a later file is allowed to switch again.
        audioSwitchedByApp = false
        val appliedLive = playback.setDecoderPreference(preference)
        val label = decoderChips[decoderChoices.indexOf(preference)]
        val message = if (appliedLive) {
            decoderAnnounceFormat.format(label)
        } else {
            decoderPendingFormat.format(label)
        }
        scope.launch { snackbarHost.showSnackbar(message) }
    }
    // The rescue the no-sound card and the remembered-codec effect share. It moves
    // the audio decoder only: the picture keeps its hardware decoder, so a file with
    // unsupported sound does not also lose smooth 4K playback. A codec handed over
    // here is remembered for the next file with the same sound.
    val rescueAudio: (String?) -> Boolean = { rememberedCodec ->
        val appliedLive = playback.rescueAudioWithFfmpeg()
        if (appliedLive) audioSwitchedByApp = true
        if (!appliedLive) {
            LogBus.w(LogTag.DECODER, "The session refused the audio decoder switch")
        }
        val message = when {
            rememberedCodec != null && appliedLive -> autoRememberedFormat.format(rememberedCodec)
            appliedLive -> audioSwitchedLabel
            else -> audioRefusedLabel
        }
        scope.launch { snackbarHost.showSnackbar(message) }
        if (rememberedCodec != null) onRememberAudioCodec(rememberedCodec)
        appliedLive
    }
    // Every automatic switch says so, with the same undo. The message and its action are
    // built in one place because three paths now switch by themselves — before the first
    // item, on auto-advance, and after a file has already gone silent — and they must not
    // drift apart in what they claim or in what Forget undoes. Announced on the screen's
    // scope, not an effect's: the switch removes the very state that restarted the effect,
    // which would cancel a snackbar shown from inside it.
    val announceAutoRescue: (String) -> Unit = { codec ->
        scope.launch {
            val result = snackbarHost.showSnackbar(
                message = autoRescuedFormat.format(codec),
                actionLabel = autoRescuedForget,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                onForgetAudioCodec(codec)
                LogBus.i(
                    LogTag.DECODER,
                    "Viewer forgot codec '$codec': no automatic switch next time",
                )
                snackbarHost.showSnackbar(autoForgottenFormat.format(codec))
            }
        }
    }

    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
    var volume by remember { mutableFloatStateOf(1f) }
    var brightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it > 0f } ?: 0.5f,
        )
    }

    val currentItem = queue.getOrNull(state.queueIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)))

    // Back belongs to the overlay, not to the Activity: one press closes one thing the
    // player opened, and the last one returns to the list the video came from.
    PlayerBackHandler(
        onDismiss = {
            when {
                showInfo -> {
                    showInfo = false
                    true
                }

                showSpeedDialog -> {
                    showSpeedDialog = false
                    true
                }

                showAspectDialog -> {
                    showAspectDialog = false
                    true
                }

                showAudioDialog -> {
                    showAudioDialog = false
                    true
                }

                showSleepDialog -> {
                    showSleepDialog = false
                    true
                }

                showEdgeDialog -> {
                    showEdgeDialog = false
                    true
                }

                else -> false
            }
        },
        onClose = {
            LogBus.i(LogTag.UI, "Back pressed in the player: returning to the list")
            closePlayer()
        },
    )

    // Set when this file's audio codec was rescued by hand before: the card is then not
    // shown and the switch below happens by itself. A refusal puts the card back.
    val autoRescueCodec = AudioSilence.autoRescueCodec(
        silent = state.silentAudio,
        preference = settings.decoderPreference,
        remembered = settings.autoFfmpegCodecs,
    )?.takeIf { state.mediaId != autoRescueRefusedFor }

    // Start (or restart) playback whenever a new queue/index arrives.
    LaunchedEffect(queue, startIndex, settings.subtitleAutoDiscovery) {
        if (queue.isEmpty()) return@LaunchedEffect
        val startItem = queue.getOrNull(startIndex.coerceIn(0, queue.lastIndex))

        // The file's header is read once, before the player is handed the queue, and that
        // one read answers both questions asked of a first item: is this a codec the viewer
        // already sent to FFmpeg — so the switch lands before the first frame instead of
        // after a stretch of silence — and is there a decoder here for its audio at all, so
        // a file that can only ever be silent says so before it starts rather than once it
        // has. Nothing is decided for most launches; the read is cached by the file's own
        // identity, so returning to a file this process already read costs nothing at all.
        val audit = startItem?.auditAudio(context)
        // Set before playback starts, so the warning is already on screen for the first
        // frame instead of arriving after the viewer has wondered why it is quiet.
        unsupportedAudio = audit?.unsupported
        val earlyRescueCodec = AudioSilence.autoRescueCodec(
            codec = audit?.codec,
            preference = settings.decoderPreference,
            remembered = settings.autoFfmpegCodecs,
        )
        if (startItem != null && earlyRescueCodec != null && !audioSwitchedByApp) {
            val startMediaId = startItem.id.toString()
            val alreadyAnnounced = autoRescuedFor == startMediaId
            if (playback.rescueAudioWithFfmpeg()) {
                autoRescuedFor = startMediaId
                audioSwitchedByApp = true
                LogBus.i(
                    LogTag.DECODER,
                    "Remembered audio codec '$earlyRescueCodec': choosing FFmpeg audio for " +
                        "'${startItem.title}' before it is prepared",
                )
                if (!alreadyAnnounced) announceAutoRescue(earlyRescueCodec)
            } else {
                LogBus.w(
                    LogTag.DECODER,
                    "The session refused the early switch for '$earlyRescueCodec'; " +
                        "the no-sound rescue still covers this file",
                )
            }
        }

        playback.play(
            items = queue,
            startIndex = startIndex,
            resumePositions = resumePositions,
            autoSubtitles = settings.subtitleAutoDiscovery,
        )
    }

    // A frame grabbed while scrubbing, decoded off the main thread. The effect restarts
    // whenever the target bucket changes, which also cancels a decode nobody wants.
    LaunchedEffect(previewTarget, state.mediaId, settings.seekPreviewEnabled) {
        val target = previewTarget
        val uri = playback.controller?.currentMediaItem?.localConfiguration?.uri
        if (target == null || uri == null || !SeekPreviewPolicy.isEnabled(settings.seekPreviewEnabled)) {
            previewFrame.value = null
            return@LaunchedEffect
        }
        val frame = withContext(Dispatchers.IO) {
            previewSource.frame(context, uri, target, previewMaxWidthPx)
        }
        previewFrame.value = frame?.let { SeekPreview(target, it) }
    }

    // A new video means new frames: drop the retriever so it does not hold the old file.
    DisposableEffect(state.mediaId) {
        onDispose {
            previewSource.release()
            previewFrame.value = null
            previewTarget = null
        }
    }

    // Auto rotation behaviour on entry.
    DisposableEffect(settings.autoRotate) {
        if (settings.autoRotate) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            if (!settings.rememberBrightness) {
                activity?.window?.attributes = activity.window.attributes.apply {
                    screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
    }

    // Watch positions are checkpointed every five seconds, not on every tick:
    // the position updates twice a second and each save is a DataStore write.
    LaunchedEffect(queue) {
        if (queue.isEmpty()) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(5_000)
            val snapshot = playback.state.value
            val item = queue.getOrNull(
                snapshot.queueIndex.coerceIn(0, queue.lastIndex),
            ) ?: continue
            if (snapshot.positionMs > 0L) {
                onSaveProgress(item, snapshot.positionMs, snapshot.durationMs)
            }
        }
    }
    DisposableEffect(currentItem?.id) {
        onDispose {
            val item = currentItem ?: return@onDispose
            val snapshot = playback.state.value
            if (snapshot.positionMs > 0L) {
                onSaveProgress(item, snapshot.positionMs, snapshot.durationMs)
            }
        }
    }

    // Controls fade out while playing.
    LaunchedEffect(controlsVisible, state.isPlaying) {
        if (controlsVisible && state.isPlaying && !locked && hud == null) {
            kotlinx.coroutines.delay(3_500)
            controlsVisible = false
        }
    }
    LaunchedEffect(hud) {
        if (hud != null) {
            kotlinx.coroutines.delay(900)
            hud = null
        }
    }

    // A sleep timer runs on wall-clock time, not on playback position: a paused video is
    // still past bedtime, and the point is to stop a video nobody is watching any more.
    LaunchedEffect(sleepTimer) {
        if (sleepTimer.deadlineMs == null) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(1_000)
            if (SleepTimerPolicy.isDue(sleepTimer, System.currentTimeMillis())) {
                LogBus.i(LogTag.PLAYER, "Sleep timer reached its deadline, pausing")
                playback.pause()
                sleepTimer = SleepTimerPolicy.OFF
                sleepChoice = null
                snackbarHost.showSnackbar(sleepFiredLabel)
                break
            }
        }
    }

    // "When this video ends" belongs to the file that was playing when it was picked, so
    // the end of that file and the arrival at the next one both count.
    LaunchedEffect(sleepTimer.endOfVideo, state.mediaId, state.playbackState) {
        if (!sleepTimer.endOfVideo) return@LaunchedEffect
        val startedId = sleepStartMediaId
        val ended = state.playbackState == Player.STATE_ENDED ||
            (startedId != null && state.mediaId != null && state.mediaId != startedId)
        if (!ended) return@LaunchedEffect
        LogBus.i(LogTag.PLAYER, "Sleep timer reached the end of its video, pausing")
        playback.pause()
        sleepTimer = SleepTimerPolicy.OFF
        sleepChoice = null
        snackbarHost.showSnackbar(sleepFiredLabel)
    }

    // A codec the viewer rescued by hand switches without a second tap. The switch is
    // live only: the saved decoder priority is left alone, so the next launch still
    // starts from the choice in Settings instead of on the software decoder because of
    // one AC-3 file.
    LaunchedEffect(state.mediaId, autoRescueCodec, state.playbackState) {
        val codec = autoRescueCodec ?: return@LaunchedEffect
        if (state.playbackState != Player.STATE_READY) return@LaunchedEffect
        if (autoRescuedFor == state.mediaId) return@LaunchedEffect
        autoRescuedFor = state.mediaId
        LogBus.i(
            LogTag.DECODER,
            "Remembered audio codec '$codec': switching the audio decoder without asking",
        )
        if (playback.rescueAudioWithFfmpeg()) {
            announceAutoRescue(codec)
        } else {
            autoRescueRefusedFor = state.mediaId
            LogBus.w(LogTag.DECODER, "The session refused the automatic switch for '$codec'")
        }
    }

    // The audio header of the item that comes next, read while this one is still playing.
    //
    // Auto-advance is the one path both earlier decisions cannot reach: the start item is
    // probed once, and then the player moves on by itself, so the next file arrives before
    // anyone has asked what its sound is. Reading it here costs one header read per
    // arrival — none for a file this process already answered for — and it is what lets
    // the switch and the warning below land on the first frames instead of after a stretch
    // of silence.
    LaunchedEffect(queue, state.queueIndex, state.repeatMode) {
        val next = when {
            state.queueIndex + 1 < queue.size -> queue[state.queueIndex + 1]
            state.repeatMode == Player.REPEAT_MODE_ALL -> queue.firstOrNull()
            else -> null
        } ?: return@LaunchedEffect
        // The answer is kept in the probe's own cache, so the arrival below is a hit and
        // opens nothing; nothing here has to hand it over.
        withContext(Dispatchers.IO) {
            AudioCodecProbe.probeMime(context, next.uri, next.probeKey())
        }
    }

    // Arrival at another item: the same decisions as the start, taken from what was read
    // ahead instead of from a header read at the last second. The first media id is
    // skipped on purpose — the early path already decided for it before it was prepared,
    // and a second decision would only announce again what the viewer has just seen.
    LaunchedEffect(state.mediaId, state.queueIndex) {
        val mediaId = state.mediaId
        val previousMediaId = arrivedMediaId
        arrivedMediaId = mediaId
        if (mediaId == null || previousMediaId == null || previousMediaId == mediaId) {
            return@LaunchedEffect
        }
        val item = queue.firstOrNull { it.id.toString() == mediaId } ?: return@LaunchedEffect
        val audit = item.auditAudio(context)
        // The warning belongs to the item that just started and to nothing else: every
        // arrival decides again, so a warning never outlives the file that earned it.
        unsupportedAudio = audit.unsupported

        if (autoRescuedFor == mediaId || autoRescueRefusedFor == mediaId) return@LaunchedEffect
        if (audioSwitchedByApp || settings.autoFfmpegCodecs.isEmpty()) return@LaunchedEffect
        val rescue = AudioSilence.autoRescueCodec(
            codec = audit.codec,
            preference = settings.decoderPreference,
            remembered = settings.autoFfmpegCodecs,
        ) ?: return@LaunchedEffect
        autoRescuedFor = mediaId
        LogBus.i(
            LogTag.DECODER,
            "Remembered audio codec '$rescue': switching the audio decoder as '${item.title}' " +
                "arrives",
        )
        if (playback.rescueAudioWithFfmpeg()) {
            audioSwitchedByApp = true
            announceAutoRescue(rescue)
        } else {
            autoRescueRefusedFor = mediaId
            LogBus.w(LogTag.DECODER, "The session refused the arrival switch for '$rescue'")
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val name = IntentHelpers.displayName(context, uri)
            val mime = IntentHelpers.subtitleMimeType(name)
            LogBus.i(LogTag.PLAYER, "Subtitle file picked: $name ($mime)")
            playback.attachSubtitle(
                MediaItem.SubtitleConfiguration.Builder(uri)
                    .setMimeType(mime)
                    .setLabel(name)
                    .setLanguage(java.util.Locale.getDefault().language)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build(),
            )
        }
    }

    Surface(color = Color.Black) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // The pinch is asked of the screen, not of the picture's layer: the
                // control bar, the hint cards and the seek bar are drawn above the
                // video, so a gesture made over one of them never reaches the layer
                // under it. playerPinch reads the screen first and consumes the two
                // fingers it uses.
                .playerPinch(enabled = settings.gesturesEnabled && !locked) { sample ->
                    zoomView = PlayerZoomPolicy.pinch(
                        view = zoomView,
                        gestureZoom = sample.gestureZoom,
                        panX = sample.panX,
                        panY = sample.panY,
                        fingersX = sample.fingersX,
                        fingersY = sample.fingersY,
                        width = sample.width,
                        height = sample.height,
                    )
                }
                .pointerInput(settings.gesturesEnabled, locked) {
                    if (!settings.gesturesEnabled || locked) return@pointerInput
                    var dragging = false
                    var mode: HudKind? = null
                    var startX = 0f
                    var startY = 0f
                    var width = size.width.toFloat()
                    var height = size.height.toFloat()
                    var dragSum = 0f
                    var seekTarget = 0L

                    detectDragGestures(
                        onDragStart = { offset ->
                            dragging = false
                            mode = null
                            startX = offset.x
                            startY = offset.y
                            dragSum = 0f
                            seekTarget = playback.state.value.positionMs
                        },
                        onDragEnd = {
                            if (mode == HudKind.SEEK) {
                                playback.seekTo(seekTarget)
                            }
                            mode = null
                            dragging = false
                            previewTarget = null
                            hud = null
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragSum += dragAmount.x + dragAmount.y
                            if (!dragging && abs(dragSum) < 18f) return@detectDragGestures
                            if (!dragging) {
                                dragging = true
                                mode = if (abs(dragAmount.x) > abs(dragAmount.y)) {
                                    HudKind.SEEK
                                } else if (startX < width / 2f) {
                                    HudKind.BRIGHTNESS
                                } else {
                                    HudKind.VOLUME
                                }
                            }
                            when (mode) {
                                HudKind.SEEK -> {
                                    width = size.width.toFloat()
                                    val duration = playback.state.value.durationMs
                                    val delta = (dragAmount.x / width) * 90_000f
                                    seekTarget = (seekTarget + delta.toLong())
                                        .coerceIn(0L, duration.coerceAtLeast(0L))
                                    previewTarget = seekTarget
                                    hud = HudState(
                                        HudKind.SEEK,
                                        Formatters.duration(seekTarget),
                                        Formatters.duration(duration),
                                        preview = previewFrame.value
                                            ?.takeIf {
                                                SeekPreviewPolicy.stillApplies(it.positionMs, seekTarget)
                                            }
                                            ?.bitmap,
                                    )
                                }

                                HudKind.BRIGHTNESS -> {
                                    height = size.height.toFloat()
                                    brightness = (brightness - dragAmount.y / height)
                                        .coerceIn(0.02f, 1f)
                                    applyBrightness(activity, brightness)
                                    hud = HudState(
                                        HudKind.BRIGHTNESS,
                                        "${(brightness * 100).toInt()}%",
                                        brightnessLabel,
                                    )
                                }

                                HudKind.VOLUME -> {
                                    height = size.height.toFloat()
                                    val delta = -dragAmount.y / height * 1.5f
                                    val current = volume + delta
                                    volume = current.coerceIn(0f, 1f)
                                    audioManager.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        (volume * maxVolume).toInt(),
                                        0,
                                    )
                                    hud = HudState(
                                        HudKind.VOLUME,
                                        "${(volume * 100).toInt()}%",
                                        volumeLabel,
                                    )
                                }

                                null -> Unit
                            }
                        },
                    )
                }
                .pointerInput(locked) {
                    detectTapGestures(
                        onTap = { if (!locked) controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            if (!locked) {
                                val forward = offset.x > size.width / 2f
                                val step = settings.seekStepMs
                                playback.seekBy(if (forward) step else -step)
                                hud = HudState(
                                    HudKind.SEEK,
                                    if (forward) seekForwardLabel else seekBackwardLabel,
                                    doubleTapSeekLabel,
                                )
                            }
                        },
                        onLongPress = {
                            if (!locked) {
                                playback.setSpeed(3f)
                                hud = HudState(HudKind.SEEK, speedBoostLabel, holdToSpeedLabel)
                            }
                        },
                    )
                },
        ) {
            // A zoom belongs to the frame it was taken on, so the next file opens at the
            // fit instead of inheriting the last one's magnification.
            LaunchedEffect(state.mediaId) { zoomView = PlayerZoomPolicy.IDLE }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds(),
            ) {
                AndroidView(
                    factory = { ctx ->
                        // Inflated rather than built, because the surface type is an
                        // attribute: a TextureView is what a transform can scale.
                        LayoutInflater.from(ctx)
                            .inflate(R.layout.view_player, null) as PlayerView
                    },
                    update = { view ->
                        view.setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        view.setShutterBackgroundColor(android.graphics.Color.BLACK)
                        view.player = playback.controller
                        view.resizeMode = aspectMode.resizeMode
                        view.keepScreenOn = settings.keepScreenOn
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomView.scale
                            scaleY = zoomView.scale
                            translationX = zoomView.panX
                            translationY = zoomView.panY
                        },
                )
            }

            if (state.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(52.dp),
                    color = Color.White,
                )
            }

            state.errorMessage?.let { message ->
                PlaybackErrorCard(
                    message = message,
                    onDismiss = { playback.togglePlayPause() },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                )
            }

            val silentAudio = state.silentAudio
            // A file nothing can decode is already explained by the card below, and
            // offering FFmpeg for it would promise a rescue that cannot exist.
            val silentHintVisible = autoRescueCodec == null &&
                unsupportedAudio == null &&
                AudioSilence.shouldOfferFfmpeg(
                silent = silentAudio,
                preference = settings.decoderPreference,
                playbackState = state.playbackState,
                dismissed = silentHintClosedFor != null && silentHintClosedFor == state.mediaId,
            )
            if (silentHintVisible && silentAudio != null) {
                SilentAudioCard(
                    codec = silentAudio.codec.ifEmpty { stringResource(R.string.player_unknown) },
                    onUseFfmpeg = {
                        LogBus.i(
                            LogTag.DECODER,
                            "Silent audio hint accepted: switching the audio decoder to FFmpeg",
                        )
                        // Only a switch that was taken closes the card: a refusal has
                        // to leave the card (and the second chance) on screen.
                        if (rescueAudio(silentAudio.codec.ifEmpty { null })) {
                            silentHintClosedFor = state.mediaId
                            // The switch remembers this video too, so the automatic
                            // path must not run again once the codec is remembered.
                            autoRescuedFor = state.mediaId
                        }
                    },
                    onDismiss = {
                        silentHintClosedFor = state.mediaId
                        LogBus.i(LogTag.DECODER, "Silent audio hint dismissed by the viewer")
                    },
                    modifier = Modifier
                        // Opposite the control bar, so a hint never lands under it.
                        .align(controlsEdge.hintAlignment())
                        .padding(horizontal = 16.dp)
                        .padding(controlsEdge.hintPadding()),
                )
            }

            val unsupported = unsupportedAudio
            if (unsupported != null && unsupportedDismissedFor != state.mediaId) {
                UnsupportedAudioCard(
                    codec = unsupported.codec.ifEmpty { stringResource(R.string.player_unknown) },
                    // A file that will never have sound is a dead end on its own; when
                    // the queue holds another video, the card is also the way out of it.
                    // A one-item queue counts: skipping would only restart this item.
                    onPlayNext = if (state.hasNext && queue.size > 1) {
                        {
                            LogBus.i(
                                LogTag.DECODER,
                                "Skipping the video no decoder here can give sound to",
                            )
                            playback.skipToNext()
                        }
                    } else {
                        null
                    },
                    onDismiss = {
                        unsupportedDismissedFor = state.mediaId
                        LogBus.i(
                            LogTag.DECODER,
                            "Unsupported-audio warning dismissed by the viewer",
                        )
                    },
                    modifier = Modifier
                        // Opposite the control bar, so a hint never lands under it.
                        .align(controlsEdge.hintAlignment())
                        .padding(horizontal = 16.dp)
                        .padding(controlsEdge.hintPadding()),
                )
            }

            hud?.let { current ->
                HudOverlay(current, modifier = Modifier.align(Alignment.Center))
            }

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                PlayerControls(
                    state = state,
                    title = currentItem?.title ?: state.title,
                    folder = currentItem?.let { folderLabel(it.folder) }.orEmpty(),
                    edge = controlsEdge,
                    locked = locked,
                    scrubProgress = scrubProgress,
                    onScrub = { fraction ->
                        scrubProgress = fraction
                        val duration = playback.state.value.durationMs
                        if (settings.seekPreviewEnabled && duration > 0L) {
                            val target = (fraction * duration).toLong()
                            previewTarget = target
                            hud = HudState(
                                HudKind.SEEK,
                                Formatters.duration(target),
                                Formatters.duration(duration),
                                preview = previewFrame.value
                                    ?.takeIf { SeekPreviewPolicy.stillApplies(it.positionMs, target) }
                                    ?.bitmap,
                            )
                        }
                    },
                    onScrubFinished = {
                        if (scrubProgress >= 0f && state.durationMs > 0L) {
                            playback.seekTo((scrubProgress * state.durationMs).toLong())
                        }
                        scrubProgress = -1f
                        previewTarget = null
                        previewFrame.value = null
                        hud = null
                    },
                    onRepeat = {
                        val mode = playback.cycleRepeatMode()
                        val label = when (mode) {
                            Player.REPEAT_MODE_ALL -> repeatAllLabel
                            Player.REPEAT_MODE_ONE -> repeatOneLabel
                            else -> repeatOffLabel
                        }
                        scope.launch {
                            snackbarHost.showSnackbar(repeatAnnounceFormat.format(label))
                        }
                    },
                    onToggleLock = { locked = !locked },
                    onChangeControlsEdge = { showEdgeDialog = true },
                    onClose = closePlayer,
                    onPlayPause = { playback.togglePlayPause() },
                    onPrevious = {
                        if (state.hasPrevious) {
                            playback.skipToPrevious()
                        } else {
                            playback.seekTo(0L)
                        }
                    },
                    onNext = {
                        if (state.hasNext) {
                            playback.skipToNext()
                        }
                    },
                    onSpeed = { showSpeedDialog = true },
                    onAspect = { showAspectDialog = true },
                    onInfo = { showInfo = !showInfo },
                    onAudio = { showAudioDialog = true },
                    onSubtitles = {
                        if (state.subtitleCount > 0) {
                            playback.setSubtitlesEnabled(true)
                        } else {
                            subtitlePicker.launch(arrayOf("*/*"))
                        }
                    },
                    onRotate = {
                        activity?.requestedOrientation =
                            if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                    },
                    onPip = { enterPip(activity, state) },
                    sleepActive = sleepTimer.isActive,
                    onSleep = { showSleepDialog = true },
                )
            }

            if (showInfo) {
                TrackInfoPanel(
                    state = state,
                    decoderPreference = settings.decoderPreference,
                    decoderChips = decoderChips,
                    onPickDecoder = { preference -> applyDecoderChoice(preference) },
                    onCopyDiagnostics = { copyDiagnostics(context, playback) },
                    modifier = Modifier
                        // Same edge as the control bar, wherever that is: this panel is
                        // what replaces it while it is open, and the title bar on the
                        // other edge stays reachable, so it can always be closed again.
                        .align(controlsEdge.infoAlignment())
                        .padding(controlsEdge.infoPadding()),
                )
            }

            PlayerSnackbarHost(
                hostState = snackbarHost,
                showInfo = showInfo,
                edge = controlsEdge,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showSpeedDialog) {
        ChoiceDialog(
            title = stringResource(R.string.dialog_speed_title),
            options = SPEED_PRESETS.map { Formatters.speed(it) },
            selected = Formatters.speed(state.speed),
            onPick = { index ->
                playback.setSpeed(SPEED_PRESETS[index])
                showSpeedDialog = false
            },
            onDismiss = { showSpeedDialog = false },
        )
    }

    if (showAspectDialog) {
        ChoiceDialog(
            title = stringResource(R.string.dialog_aspect_title),
            options = AspectMode.entries.map { stringResource(it.labelRes) },
            selected = stringResource(aspectMode.labelRes),
            onPick = { index ->
                aspectMode = AspectMode.entries[index]
                showAspectDialog = false
            },
            onDismiss = { showAspectDialog = false },
        )
    }

    if (showAudioDialog) {
        val audioTracks = state.audioTracks
        val emptyLabel = stringResource(R.string.player_waiting_tracks)
        ChoiceDialog(
            title = stringResource(R.string.dialog_audio_title),
            options = if (audioTracks.isEmpty()) listOf(emptyLabel) else audioTracks.map { it.label },
            selected = audioTracks.firstOrNull { it.selected }?.label.orEmpty(),
            onPick = { index ->
                playback.selectAudioTrack(index)
                showAudioDialog = false
            },
            onDismiss = { showAudioDialog = false },
        )
    }

    if (showSleepDialog) {
        val minuteChoices = SleepTimerPolicy.MINUTES
        val options = minuteChoices.map { stringResource(R.string.sleep_minutes, it) } +
            stringResource(R.string.sleep_end_of_video) +
            stringResource(R.string.sleep_off)
        val selected = when (sleepChoice) {
            null -> stringResource(R.string.sleep_off)
            SleepTimerPolicy.END_OF_VIDEO -> stringResource(R.string.sleep_end_of_video)
            else -> stringResource(R.string.sleep_minutes, sleepChoice ?: 0)
        }
        ChoiceDialog(
            title = stringResource(R.string.player_sleep),
            options = options,
            selected = selected,
            onPick = { index ->
                val message = when {
                    index < minuteChoices.size -> {
                        val minutes = minuteChoices[index]
                        sleepTimer = SleepTimerPolicy.after(minutes, System.currentTimeMillis())
                        sleepChoice = minutes
                        sleepStartMediaId = null
                        sleepSetMinutesFormat.format(minutes)
                    }

                    index == minuteChoices.size -> {
                        sleepTimer = SleepTimerPolicy.untilEndOfVideo()
                        sleepChoice = SleepTimerPolicy.END_OF_VIDEO
                        sleepStartMediaId = state.mediaId
                        sleepSetEndLabel
                    }

                    else -> {
                        sleepTimer = SleepTimerPolicy.OFF
                        sleepChoice = null
                        sleepStartMediaId = null
                        sleepSetOffLabel
                    }
                }
                showSleepDialog = false
                LogBus.i(LogTag.PLAYER, "Sleep timer: $message")
                scope.launch { snackbarHost.showSnackbar(message) }
            },
            onDismiss = { showSleepDialog = false },
        )
    }

    if (showEdgeDialog) {
        val edges = ControlsEdge.entries
        ChoiceDialog(
            title = stringResource(R.string.dialog_controls_edge_title),
            options = edges.map { controlsEdgeLabel(it) },
            selected = controlsEdgeLabel(controlsEdge),
            onPick = { index ->
                showEdgeDialog = false
                onSetControlsEdge(edges[index])
            },
            onDismiss = { showEdgeDialog = false },
        )
    }
}

/**
 * Back while the player overlay is up.
 *
 * The press used to reach the Activity, which then finished: leaving a video also left
 * the app. This takes the press instead, asks [onDismiss] to close one thing at a time —
 * the stream panel, a picker — and calls [onClose] only when nothing is left to close, so
 * the overlay really leaves for the list it came from. [onDismiss] answers whether it
 * closed something.
 *
 * Hoisted out of [PlayerScreen] so a device test can press the button the system presses
 * and watch a host activity survive it.
 */
@Composable
internal fun PlayerBackHandler(onDismiss: () -> Boolean, onClose: () -> Unit) {
    BackHandler {
        if (!onDismiss()) onClose()
    }
}

/**
 * The overlay above the picture: the title bar on one edge, the seek bar and the
 * buttons on another. [edge] says which edge the bar takes — along the top or bottom as
 * a full-width row, or along a side as a narrow panel — and the title bar moves to the
 * opposite one, so the bar can get out of the way of a hand or a stand.
 *
 * Not private only so a device test can measure which edge each half lands on; there
 * is no other caller.
 */
@Composable
internal fun PlayerControls(
    state: PlayerUiState,
    title: String,
    folder: String,
    edge: ControlsEdge,
    locked: Boolean,
    scrubProgress: Float,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onToggleLock: () -> Unit,
    onChangeControlsEdge: () -> Unit,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSpeed: () -> Unit,
    onRepeat: () -> Unit,
    onAspect: () -> Unit,
    onInfo: () -> Unit,
    onAudio: () -> Unit,
    onSubtitles: () -> Unit,
    onRotate: () -> Unit,
    onPip: () -> Unit,
    sleepActive: Boolean = false,
    onSleep: () -> Unit = {},
) {
    val panelEdge = edge.panelAlignment()
    val headerEdge = edge.headerAlignment()
    // The buttons in one list, because the bar is drawn in two shapes: a row along the
    // top or bottom edge, and a narrow grid along a side edge. Both take the same set.
    val actions = listOf(
        ControlAction(
            if (locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
            stringResource(if (locked) R.string.player_unlock else R.string.player_lock),
            Color.White,
            onToggleLock,
        ),
        ControlAction(
            Icons.Filled.SkipPrevious,
            stringResource(R.string.player_previous),
            Color.White,
            onPrevious,
        ),
        ControlAction(
            if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play),
            Color.White,
            onPlayPause,
            large = true,
        ),
        ControlAction(
            Icons.Filled.SkipNext,
            stringResource(R.string.player_next),
            Color.White,
            onNext,
        ),
        ControlAction(
            Icons.Filled.LibraryMusic,
            stringResource(R.string.player_audio_tracks),
            Color.White,
            onAudio,
        ),
        ControlAction(
            Icons.Filled.Subtitles,
            stringResource(R.string.player_subtitles),
            Color.White,
            onSubtitles,
        ),
        ControlAction(
            if (state.repeatMode == Player.REPEAT_MODE_ONE) {
                Icons.Filled.RepeatOne
            } else {
                Icons.Filled.Repeat
            },
            // "Repeat this video" alone is a sentence, not a state: with the mode named
            // after the colon, the button says which of the three it is in and the
            // snackbar says the same thing when it moves.
            stringResource(
                R.string.player_repeat_announce,
                stringResource(
                    when (state.repeatMode) {
                        Player.REPEAT_MODE_ALL -> R.string.player_repeat_all
                        Player.REPEAT_MODE_ONE -> R.string.player_repeat_one
                        else -> R.string.player_repeat_off
                    },
                ),
            ),
            if (state.repeatMode == Player.REPEAT_MODE_OFF) {
                Color.White.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.primary
            },
            onRepeat,
        ),
        ControlAction(
            Icons.Filled.Speed,
            stringResource(R.string.player_speed, Formatters.speed(state.speed)),
            Color.White,
            onSpeed,
        ),
        ControlAction(
            Icons.Filled.AspectRatio,
            stringResource(R.string.player_aspect),
            Color.White,
            onAspect,
        ),
        ControlAction(
            Icons.Filled.ScreenRotation,
            stringResource(R.string.player_rotate),
            Color.White,
            onRotate,
        ),
    )

    // What a screen reader hears for the times on the bar. Left as two loose numbers
    // they arrive as "0:30" and "1:30" with nothing joining them, and the slider itself
    // would report a bare percentage, which says nothing about where in the video a
    // seek is about to land. Both now speak the same sentence, and while a thumb is on
    // the bar the sentence follows the target rather than the position playing behind it.
    val shownPositionMs = if (scrubProgress >= 0f && state.durationMs > 0L) {
        (scrubProgress * state.durationMs).toLong()
    } else {
        state.positionMs
    }
    val positionLabel = Formatters.duration(shownPositionMs)
    val durationLabel = if (state.durationMs > 0L) {
        Formatters.duration(state.durationMs)
    } else {
        stringResource(R.string.player_unknown_duration)
    }
    val seekLabel = stringResource(R.string.player_seek_state, positionLabel, durationLabel)
    val queueLabel = stringResource(
        R.string.player_queued_position,
        state.queueIndex + 1,
        state.queueSize,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .align(headerEdge)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.player_close),
                    tint = Color.White,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (folder.isNotBlank()) {
                    Text(
                        text = folder,
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onChangeControlsEdge) {
                Icon(
                    // The arrow points at the edge the bar is on now, so the icon is the
                    // state; the description says which edge that is and what a tap does.
                    edge.icon,
                    contentDescription = stringResource(
                        R.string.player_controls_place,
                        controlsEdgeLabel(edge),
                    ),
                    tint = Color.White,
                )
            }
            IconButton(onClick = onInfo) {
                Icon(
                    Icons.Filled.Info,
                    contentDescription = stringResource(R.string.player_info),
                    tint = Color.White,
                )
            }
            IconButton(onClick = onSleep) {
                Icon(
                    Icons.Filled.Timer,
                    contentDescription = stringResource(R.string.player_sleep),
                    // Tinted while a timer runs, the way repeat names its mode: the icon
                    // itself cannot say whether it is set.
                    tint = if (sleepActive) MaterialTheme.colorScheme.primary else Color.White,
                )
            }
            IconButton(onClick = onPip) {
                Icon(
                    Icons.Filled.PictureInPictureAlt,
                    contentDescription = stringResource(R.string.player_pip),
                    tint = Color.White,
                )
            }
        }

        if (edge.isSide) {
            SideControlsPanel(
                actions = actions,
                positionLabel = positionLabel,
                durationLabel = durationLabel,
                seekLabel = seekLabel,
                queueLabel = queueLabel,
                bufferedLabel = if (state.bufferedMs > state.positionMs) {
                    stringResource(
                        R.string.player_buffered,
                        Formatters.duration(state.bufferedMs - state.positionMs),
                    )
                } else {
                    null
                },
                queueCounter = if (state.queueSize > 1) {
                    stringResource(
                        R.string.player_queued_counter,
                        state.queueIndex + 1,
                        state.queueSize,
                    )
                } else {
                    null
                },
                progress = if (scrubProgress >= 0f) scrubProgress else state.progress,
                hasDuration = state.durationMs > 0L,
                onScrub = onScrub,
                onScrubFinished = onScrubFinished,
                modifier = Modifier.align(panelEdge),
            )
        } else {
            Column(
                modifier = Modifier
                    .align(panelEdge)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (state.durationMs > 0L) {
                    Slider(
                        value = if (scrubProgress >= 0f) scrubProgress else state.progress,
                        onValueChange = onScrub,
                        onValueChangeFinished = onScrubFinished,
                        modifier = Modifier.semantics { stateDescription = seekLabel },
                        colors = seekBarColors(),
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier.clearAndSetSemantics {
                            contentDescription = seekLabel
                        },
                    ) {
                        Text(
                            text = positionLabel,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = durationLabel,
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    if (state.bufferedMs > state.positionMs) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                R.string.player_buffered,
                                Formatters.duration(state.bufferedMs - state.positionMs),
                            ),
                            color = Color.White.copy(alpha = 0.5f),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (state.queueSize > 1) {
                        Text(
                            text = stringResource(
                                R.string.player_queued_counter,
                                state.queueIndex + 1,
                                state.queueSize,
                            ),
                            // Drawn as "1/3"; spoken, that is "one slash three". Replacing
                            // the text keeps the number from being read twice.
                            modifier = Modifier.clearAndSetSemantics {
                                contentDescription = queueLabel
                            },
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    actions.forEach { action -> ControlButton(action) }
                }
            }
        }
    }
}

/** The width of the bar when it stands along the left or right edge. */
private val SIDE_PANEL_WIDTH = 216.dp

/**
 * The most of the width the panel may take. In landscape 216 dp is about a third of the
 * picture, but a phone held upright is only around 360 dp wide, and a fixed panel would
 * cover most of it — the bar would stop reading as an edge and start reading as a screen
 * of its own.
 */
private const val SIDE_PANEL_WIDTH_SHARE = 0.45f

/** Below this the panel cannot hold three buttons beside the seek bar, so it holds two. */
private val SIDE_PANEL_NARROW_WIDTH = 200.dp

/** Three 48 dp buttons fit the panel beside a seek bar and still leave it readable. */
private const val SIDE_PANEL_BUTTONS_PER_ROW = 3

private fun ControlsEdge.panelAlignment(): Alignment = when (this) {
    ControlsEdge.TOP -> Alignment.TopCenter
    ControlsEdge.BOTTOM -> Alignment.BottomCenter
    ControlsEdge.LEFT -> Alignment.CenterStart
    ControlsEdge.RIGHT -> Alignment.CenterEnd
}

/**
 * Where the title bar goes. It always takes a different edge from the bar, so the close
 * button is never behind the seek bar. Both side panels leave the bar along the top,
 * which is where a title belongs, and start below it.
 */
private fun ControlsEdge.headerAlignment(): Alignment = when (this) {
    ControlsEdge.TOP -> Alignment.BottomStart
    ControlsEdge.BOTTOM, ControlsEdge.LEFT, ControlsEdge.RIGHT -> Alignment.TopStart
}

/** Opposite the bar, so a hint card never lands under it. */
private fun ControlsEdge.hintAlignment(): Alignment = when (this) {
    ControlsEdge.TOP -> Alignment.BottomCenter
    ControlsEdge.BOTTOM -> Alignment.TopCenter
    ControlsEdge.LEFT -> Alignment.CenterEnd
    ControlsEdge.RIGHT -> Alignment.CenterStart
}

private fun ControlsEdge.hintPadding(): PaddingValues = when (this) {
    ControlsEdge.TOP -> PaddingValues(bottom = 72.dp)
    ControlsEdge.BOTTOM -> PaddingValues(top = 72.dp)
    ControlsEdge.LEFT, ControlsEdge.RIGHT -> PaddingValues(vertical = 16.dp)
}

/** The stream panel replaces the bar while it is open, so it takes the same edge. */
private fun ControlsEdge.infoAlignment(): Alignment = when (this) {
    ControlsEdge.TOP -> Alignment.TopCenter
    ControlsEdge.BOTTOM -> Alignment.BottomCenter
    ControlsEdge.LEFT, ControlsEdge.RIGHT -> Alignment.Center
}

private fun ControlsEdge.infoPadding(): PaddingValues = when (this) {
    ControlsEdge.LEFT -> PaddingValues(
        start = SIDE_PANEL_WIDTH + 16.dp,
        top = 16.dp,
        end = 16.dp,
        bottom = 16.dp,
    )

    ControlsEdge.RIGHT -> PaddingValues(
        start = 16.dp,
        top = 16.dp,
        end = SIDE_PANEL_WIDTH + 16.dp,
        bottom = 16.dp,
    )

    else -> PaddingValues(16.dp)
}

/** The arrow on the button points at the edge the bar is on now. */
private val ControlsEdge.icon: ImageVector
    get() = when (this) {
        ControlsEdge.TOP -> Icons.Filled.VerticalAlignTop
        ControlsEdge.BOTTOM -> Icons.Filled.VerticalAlignBottom
        ControlsEdge.LEFT -> Icons.AutoMirrored.Filled.KeyboardArrowLeft
        ControlsEdge.RIGHT -> Icons.AutoMirrored.Filled.KeyboardArrowRight
    }

/** One button of the control bar, so the row and the side grid draw the same set. */
private data class ControlAction(
    val icon: ImageVector,
    val label: String,
    val tint: Color,
    val onClick: () -> Unit,
    val large: Boolean = false,
)

@Composable
private fun ControlButton(action: ControlAction) {
    IconButton(onClick = action.onClick) {
        Icon(
            action.icon,
            contentDescription = action.label,
            tint = action.tint,
            modifier = if (action.large) Modifier.size(42.dp) else Modifier,
        )
    }
}

@Composable
private fun seekBarColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = Color.White.copy(alpha = 0.3f),
)

/**
 * The bar standing along the left or right edge.
 *
 * A phone in landscape is not tall enough for the full row of buttons, so the seek bar is
 * turned upright and the buttons stack in a narrow grid beside it. The panel starts below
 * the title bar and stops short of the bottom edge, which keeps both of them reachable
 * and the middle of the picture clear.
 */
@Composable
private fun SideControlsPanel(
    actions: List<ControlAction>,
    positionLabel: String,
    durationLabel: String,
    seekLabel: String,
    queueLabel: String,
    bufferedLabel: String?,
    queueCounter: String?,
    progress: Float,
    hasDuration: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxHeight()) {
        // Narrowed to the share above: a panel that covers half the picture in portrait is
        // no longer an edge. Two buttons a row keep the controls inside what is left, and
        // the seek bar gives up a little room to make it fit.
        val panelWidth = minOf(SIDE_PANEL_WIDTH, maxWidth * SIDE_PANEL_WIDTH_SHARE)
        val narrow = panelWidth < SIDE_PANEL_NARROW_WIDTH
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .width(panelWidth)
                .padding(top = HEADER_CLEARANCE, bottom = 8.dp)
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasDuration) {
                VerticalSeekBar(
                    value = progress,
                    onValueChange = onScrub,
                    onValueChangeFinished = onScrubFinished,
                    seekLabel = seekLabel,
                    modifier = Modifier
                        .width(if (narrow) 32.dp else 40.dp)
                        .fillMaxHeight(),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(modifier = Modifier.clearAndSetSemantics { contentDescription = seekLabel }) {
                    Text(
                        text = positionLabel,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = durationLabel,
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                bufferedLabel?.let { label ->
                    Text(
                        text = label,
                        color = Color.White.copy(alpha = 0.5f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                queueCounter?.let { counter ->
                    Text(
                        text = counter,
                        modifier = Modifier.clearAndSetSemantics {
                            contentDescription = queueLabel
                        },
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Spacer(Modifier.height(4.dp))
                actions.chunked(if (narrow) 2 else SIDE_PANEL_BUTTONS_PER_ROW).forEach { row ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        row.forEach { action -> ControlButton(action) }
                    }
                }
            }
        }
    }
}

/**
 * The seek bar laid on its side.
 *
 * A Slider measures itself horizontally, so it is given the panel's height as its width
 * and then turned a quarter turn counter-clockwise: the start of the track ends up at the
 * bottom, and the video plays upwards the way a volume slider does. The rotation is a
 * graphics-layer transform, so touches are turned with the picture.
 */
@Composable
private fun VerticalSeekBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    seekLabel: String,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = maxHeight, height = 56.dp)
                .rotate(-90f),
        ) {
            Slider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .semantics { stateDescription = seekLabel },
                colors = seekBarColors(),
            )
        }
    }
}

@Composable
private fun HudOverlay(hud: HudState, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = Color.Black.copy(alpha = 0.72f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            hud.preview?.let { frame ->
                Image(
                    bitmap = frame.asImageBitmap(),
                    contentDescription = stringResource(R.string.player_seek_preview),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(220.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.height(10.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when (hud.kind) {
                        HudKind.BRIGHTNESS -> Icons.Filled.Brightness6
                        HudKind.VOLUME -> Icons.AutoMirrored.Filled.VolumeUp
                        HudKind.SEEK -> Icons.Filled.PlayArrow
                    },
                    contentDescription = null,
                    tint = Color.White,
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = hud.primary,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = hud.secondary,
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackInfoPanel(
    state: PlayerUiState,
    decoderPreference: DecoderPreference,
    decoderChips: List<String>,
    onPickDecoder: (DecoderPreference) -> Unit,
    onCopyDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.player_streams_title), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            InfoLine(
                stringResource(R.string.player_stream_video),
                state.videoCodec ?: stringResource(R.string.player_waiting_tracks),
            )
            InfoLine(
                stringResource(R.string.player_stream_audio),
                state.audioCodec ?: if (state.silentAudio != null) {
                    stringResource(R.string.player_audio_not_decoded)
                } else {
                    stringResource(R.string.player_waiting_tracks)
                },
            )
            InfoLine(
                stringResource(R.string.player_stream_subtitles),
                state.textCodec ?: stringResource(R.string.player_none_selected),
            )
            InfoLine(
                stringResource(R.string.player_stream_frame_size),
                if (state.videoWidth > 0) {
                    "${state.videoWidth}x${state.videoHeight}"
                } else {
                    stringResource(R.string.player_unknown)
                },
            )
            InfoLine(
                stringResource(R.string.player_stream_audio_tracks),
                // The picker is the list of audio tracks in the file, so it is also the
                // count: a second counter drifted from it when a track was not selected.
                state.audioTracks.size.toString(),
            )
            InfoLine(
                stringResource(R.string.player_stream_subtitles_loaded),
                state.subtitleCount.toString(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(
                    R.string.player_decoder_current,
                    decoderPreferenceLabel(decoderPreference),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecoderPreference.entries.forEachIndexed { index, entry ->
                    FilterChip(
                        selected = entry == decoderPreference,
                        onClick = { onPickDecoder(entry) },
                        label = {
                            Text(
                                text = decoderChips[index],
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onCopyDiagnostics) {
                Text(stringResource(R.string.player_copy_diagnostics))
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(112.dp),
        )
        Text(text = value, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * The player's own snackbar host.
 *
 * The player is a full-screen overlay outside the app's `Scaffold`, so the host there
 * is never composed while a video is open: without this one, every announcement made
 * in the player — repeat mode, decoder switch — waits for a host that does not exist.
 * It sits above the control bar, and higher while the stream panel is open, because
 * that panel is anchored to the same edge. When the bar was moved to the top, the only
 * thing at this edge is the title bar, so the message drops closer to it. Kept as its
 * own composable so a device test can prove that it really renders a message.
 */
@Composable
fun PlayerSnackbarHost(
    hostState: SnackbarHostState,
    showInfo: Boolean,
    edge: ControlsEdge = ControlsEdge.BOTTOM,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
            .padding(horizontal = 16.dp)
            .padding(
                bottom = when {
                    // A bar on a side edge leaves the bottom free, unless the stream
                    // panel is open, which sits beside the picture.
                    edge.isSide -> if (showInfo) STREAM_PANEL_CLEARANCE else 16.dp
                    // With the bar at the top the stream panel follows it there, so the
                    // only thing left at this edge is the title bar.
                    edge == ControlsEdge.TOP -> HEADER_CLEARANCE
                    showInfo -> STREAM_PANEL_CLEARANCE
                    else -> CONTROL_BAR_CLEARANCE
                },
            ),
    )
}

@Composable
private fun SilentAudioCard(
    codec: String,
    onUseFfmpeg: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.96f),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 10.dp, end = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.VolumeOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.player_silent_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = stringResource(R.string.player_silent_body, codec),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            TextButton(onClick = onUseFfmpeg) {
                Text(stringResource(R.string.player_silent_action))
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.player_silent_dismiss),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

/**
 * The warning for a file whose audio nothing on this device can decode.
 *
 * It offers no decoder switch, unlike [SilentAudioCard]: FFmpeg is the fix for a track the
 * platform refuses, and it is not a fix for a codec no decoder anywhere names. What the
 * card can do is say why the picture is quiet before the viewer has to wonder, and — when
 * [onPlayNext] is there, because the queue holds another video — offer the only way
 * forward that ends the silence: the next file.
 */
@Composable
private fun UnsupportedAudioCard(
    codec: String,
    onPlayNext: (() -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.96f),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 10.dp, end = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.VolumeOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.player_undecodable_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = stringResource(R.string.player_undecodable_body, codec),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (onPlayNext != null) {
                TextButton(onClick = onPlayNext) {
                    Text(
                        text = stringResource(R.string.player_undecodable_next),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.player_undecodable_dismiss),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun PlaybackErrorCard(message: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.player_error_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.player_error_retry)) }
        }
    }
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<String>,
    selected: String,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                val selectedMark = stringResource(R.string.dialog_selected)
                options.forEachIndexed { index, label ->
                    TextButton(
                        onClick = { onPick(index) },
                        // The ✓ in the label is ink only; this is what a screen reader
                        // uses to say which row is the one already chosen. `this` is the
                        // semantics property — the bare name is the parameter above.
                        modifier = Modifier.semantics { this.selected = label == selected },
                    ) {
                        Text(
                            text = if (label == selected) {
                                selectedMark.format(label)
                            } else {
                                label
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        },
    )
}

private fun applyBrightness(activity: Activity?, value: Float) {
    val window = activity?.window ?: return
    val attributes = window.attributes
    attributes.screenBrightness = value.coerceIn(0.02f, 1f)
    window.attributes = attributes
}

private fun enterPip(activity: ComponentActivity?, state: PlayerUiState) {
    if (activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val width = state.videoWidth.takeIf { it > 0 } ?: 16
    val height = state.videoHeight.takeIf { it > 0 } ?: 9
    runCatching {
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(width, height))
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setAutoEnterEnabled(true)
                    setSeamlessResizeEnabled(true)
                }
            }
            .build()
        activity.enterPictureInPictureMode(params)
        LogBus.i(LogTag.UI, "Entered PiP with aspect $width:$height")
    }.onFailure {
        LogBus.w(LogTag.UI, "PiP was refused by the system", it)
    }
}

private fun copyDiagnostics(context: Context, playback: PlaybackViewModel) {
    runCatching {
        val text = Diagnostics.summary(context, playback.controller)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(
            android.content.ClipData.newPlainText(
                context.getString(R.string.clipboard_diagnostics),
                text,
            ),
        )
        LogBus.i(LogTag.EXPORT, "Diagnostics copied to the clipboard (${text.length} chars)")
    }.onFailure {
        LogBus.e(LogTag.EXPORT, "Copying diagnostics failed", it)
    }
}
