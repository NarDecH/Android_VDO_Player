package com.nardech.vdoplayer.ui.player

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nardech.vdoplayer.R
import com.nardech.vdoplayer.data.AppSettings
import com.nardech.vdoplayer.playback.PlaybackViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The two ways out of a zoom, asked of the screen that owns them.
 *
 * A magnification is only good for the frame it was taken on, so the player drops it when
 * it closes and when the app shrinks into picture-in-picture — a panned, magnified frame in
 * that small window shows a crop of the middle of the video with no way to get the edges
 * back. Both resets live in `PlayerScreen`, which is why `PlayerPinchTest` cannot reach
 * them: that test drives the surface, and these two are the screen's own decisions.
 *
 * The screen is composed for real, with an empty queue and a `PlaybackViewModel` that is
 * never asked to connect, so no service, media session or file is involved; the picture is
 * therefore a `PlayerView` with no player, which is exactly enough for a pinch to land in
 * the surface's own layer.
 */
@RunWith(AndroidJUnit4::class)
class PlayerZoomResetTest {

    @get:Rule
    val compose = createComposeRule()

    private val application: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun closingThePlayerPutsThePictureBackOnTheFit() {
        val zoom = mutableStateOf(PlayerZoomPolicy.IDLE)
        val inPip = mutableStateOf(false)
        var closed = false
        composePlayer(zoom = zoom, inPip = inPip, onClose = { closed = true })

        pinchThePicture()
        assertTrue("the pinch has to zoom first, or the reset proves nothing", zoom.value.scale > 1f)

        compose.onNodeWithContentDescription(closeLabel).performClick()
        compose.waitForIdle()

        assertEquals("closing the player opens the next one at 1x", 1f, zoom.value.scale, 0f)
        assertEquals("with nothing panned away", 0f, zoom.value.panX, 0f)
        assertEquals("with nothing panned away", 0f, zoom.value.panY, 0f)
        assertTrue("the screen should have been left", closed)
    }

    @Test
    fun enteringPictureInPicturePutsThePictureBackOnTheFit() {
        val zoom = mutableStateOf(PlayerZoomPolicy.IDLE)
        val inPip = mutableStateOf(false)
        composePlayer(zoom = zoom, inPip = inPip)

        pinchThePicture()
        assertTrue("the pinch has to zoom first, or the reset proves nothing", zoom.value.scale > 1f)

        // What MainActivity's own callback does when the window shrinks — including the
        // auto-enter path, which never passes through the button.
        inPip.value = true
        compose.waitForIdle()

        assertEquals("the small window shows the whole frame, at 1x", 1f, zoom.value.scale, 0f)
        assertEquals("with nothing panned away", 0f, zoom.value.panX, 0f)
        assertEquals("with nothing panned away", 0f, zoom.value.panY, 0f)
    }

    /** The whole player screen, with the two things these tests need to watch. */
    private fun composePlayer(
        zoom: MutableState<VideoZoom>,
        inPip: State<Boolean>,
        onClose: () -> Unit = {},
    ) {
        compose.setContent {
            PlayerScreen(
                playback = remember { PlaybackViewModel(application) },
                queue = emptyList(),
                startIndex = 0,
                // Left alone, so the test activity is not asked to follow the sensor.
                settings = AppSettings(autoRotate = false),
                snackbarHost = remember { SnackbarHostState() },
                resumePositions = emptyMap(),
                onSaveProgress = { _, _, _ -> },
                onSetDecoderPreference = {},
                onRememberAudioCodec = {},
                onForgetAudioCodec = {},
                onSetControlsEdge = {},
                onClose = onClose,
                inPip = inPip.value,
                zoomState = zoom,
            )
        }
    }

    /** Two fingers on the middle of the screen: the layer the picture is drawn in. */
    private fun pinchThePicture() {
        compose.onRoot().performTouchInput {
            pinch(
                start0 = center - Offset(SPREAD, 0f),
                end0 = center - Offset(WIDE, 0f),
                start1 = center + Offset(SPREAD, 0f),
                end1 = center + Offset(WIDE, 0f),
                durationMillis = 200L,
            )
        }
        compose.waitForIdle()
    }

    private companion object {
        /** Fingers start this far from the middle, then this far. */
        const val SPREAD = 40f
        const val WIDE = 160f
    }

    private val closeLabel: String
        get() = application.getString(R.string.player_close)
}
