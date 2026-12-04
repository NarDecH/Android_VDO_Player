package com.nardech.vdoplayer.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The pinch, driven by real two-finger input through the player's own surface.
 *
 * [PlayerPinchTest] subjects are the three claims that cannot be checked by compiling and
 * that a JVM test cannot see, because the gesture itself is what is under test: the events
 * have to reach the surface at all, especially where the controls are drawn over the video;
 * the point between the fingers has to stay under them while the picture grows; and a new
 * file has to open at the fit again instead of inheriting the last magnification.
 *
 * `PlayerZoomPolicyTest` already pins the arithmetic, so what is tested here is the wiring
 * around it: which events arrive, where they land, and when the state is dropped. A device
 * test rather than a JVM one because only real input dispatch can answer any of that, and
 * `PlayerZoomSurface` rather than the whole `PlayerScreen` because the screen around it
 * needs playback, a media session and a file before it draws.
 */
@RunWith(AndroidJUnit4::class)
class PlayerPinchTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun pinchOverAButtonZoomsThePictureInsteadOfPressingIt() {
        val zoom = mutableStateOf(PlayerZoomPolicy.IDLE)
        var presses = 0

        compose.setContent {
            PlayerZoomSurface(
                mediaId = "first",
                gesturesEnabled = true,
                zoomState = zoom,
                modifier = Modifier.size(SURFACE),
                video = { Video() },
            ) {
                Button(
                    onClick = { presses++ },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(BUTTON),
                ) {
                    Text("Play")
                }
            }
        }

        compose.onNodeWithTag(BUTTON).performTouchInput {
            pinch(
                start0 = center - Offset(SPREAD, 0f),
                end0 = center - Offset(WIDE, 0f),
                start1 = center + Offset(SPREAD, 0f),
                end1 = center + Offset(WIDE, 0f),
                durationMillis = GESTURE_MS,
            )
        }
        compose.waitForIdle()

        assertTrue("the pinch should magnify the picture, not ignore it", zoom.value.scale > 1f)
        assertEquals("the button under the fingers must not be pressed", 0, presses)
    }

    @Test
    fun thePointBetweenTheFingersStaysUnderThemWhileZooming() {
        val zoom = mutableStateOf(PlayerZoomPolicy.IDLE)
        // Where the middle of the gesture was, and the surface it was made on.
        var anchor = Offset.Unspecified
        var surface = IntSize.Zero

        compose.setContent {
            PlayerZoomSurface(
                mediaId = "first",
                gesturesEnabled = true,
                zoomState = zoom,
                modifier = Modifier.size(SURFACE),
                video = { Video() },
            )
        }

        compose.onNodeWithTag(VIDEO).performTouchInput {
            surface = visibleSize
            // Deliberately off the middle of the screen: a pinch anchored in the centre
            // would not tell an anchored zoom from one that simply grew in place.
            val middle = Offset(visibleSize.width * 0.3f, visibleSize.height * 0.35f)
            anchor = middle
            pinch(
                start0 = middle - Offset(SPREAD, SPREAD / 2f),
                end0 = middle - Offset(WIDE, WIDE / 2f),
                start1 = middle + Offset(SPREAD, SPREAD / 2f),
                end1 = middle + Offset(WIDE, WIDE / 2f),
                durationMillis = GESTURE_MS,
            )
        }
        compose.waitForIdle()

        val view = zoom.value
        assertTrue("the fingers did not magnify anything", view.scale > 1f)
        // The picture point that was between the fingers at the start, and where the
        // layer's own transform puts it afterwards: scale about the middle plus the pan.
        val middleX = surface.width / 2f
        val middleY = surface.height / 2f
        val layerX = anchor.x - middleX
        val layerY = anchor.y - middleY
        val screenX = middleX + view.scale * layerX + view.panX
        val screenY = middleY + view.scale * layerY + view.panY
        assertTrue(
            "the point pinched at $anchor moved to ($screenX, $screenY)",
            abs(screenX - anchor.x) <= TOLERANCE_PX && abs(screenY - anchor.y) <= TOLERANCE_PX,
        )
    }

    @Test
    fun aNewFileOpensAtTheFitAgain() {
        val mediaId = mutableStateOf("first")
        val zoom = mutableStateOf(PlayerZoomPolicy.IDLE)

        compose.setContent {
            PlayerZoomSurface(
                mediaId = mediaId.value,
                gesturesEnabled = true,
                zoomState = zoom,
                modifier = Modifier.size(SURFACE),
                video = { Video() },
            )
        }

        compose.onNodeWithTag(VIDEO).performTouchInput {
            pinch(
                start0 = center - Offset(SPREAD, 0f),
                end0 = center - Offset(WIDE, 0f),
                start1 = center + Offset(SPREAD, 0f),
                end1 = center + Offset(WIDE, 0f),
                durationMillis = GESTURE_MS,
            )
        }
        compose.waitForIdle()
        assertTrue("the pinch did not zoom, so the reset proves nothing", zoom.value.scale > 1f)

        mediaId.value = "second"
        compose.waitForIdle()

        assertEquals("a new file opens at 1x", 1f, zoom.value.scale, 0f)
        assertEquals("with nothing panned away", 0f, zoom.value.panX, 0f)
        assertEquals("with nothing panned away", 0f, zoom.value.panY, 0f)
    }

    /** The picture's place on the surface: what the transform is applied to. */
    @Composable
    private fun Video() {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(VIDEO)
                .background(Color.DarkGray),
        )
    }

    private companion object {
        const val BUTTON = "control-button"
        const val VIDEO = "video-layer"

        val SURFACE = 400.dp

        /** Fingers started this far from the middle of the gesture, then this far. */
        const val SPREAD = 40f
        const val WIDE = 160f

        /** Long enough that the pinch carries more than a single move to read. */
        const val GESTURE_MS = 200L

        /** A pixel of slack for the rounding in the injected positions. */
        const val TOLERANCE_PX = 2f
    }
}
