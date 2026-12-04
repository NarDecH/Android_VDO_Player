package com.nardech.vdoplayer.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The pinch has to work where the buttons are.
 *
 * The player draws its control bar, hint cards and seek bar over the video, so the layer
 * that holds the picture is only the visible part of the screen: a gesture made over the
 * bar reaches the bar and never the video. Moving the gesture onto the screen — asked at
 * the Initial pass, and consumed there — is the fix, and this is what shows it: a button
 * filling the area, two fingers pinching over it, and the picture scaling instead of the
 * button being pressed.
 *
 * A device test rather than a JVM one because the gesture itself is the subject: the
 * arithmetic is already pinned by `PlayerZoomPolicyTest`, and only real input dispatch can
 * say whether the events reach the modifier at all. It drives [playerPinch] directly
 * because the whole player screen needs playback, a media session and a file to draw.
 */
@RunWith(AndroidJUnit4::class)
class PlayerPinchTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun pinchOverAButtonZoomsThePictureInsteadOfPressingIt() {
        var zoom = PlayerZoomPolicy.IDLE
        var presses = 0

        compose.setContent {
            Box(
                modifier = Modifier
                    .size(400.dp)
                    .playerPinch(enabled = true) { sample ->
                        zoom = PlayerZoomPolicy.pinch(
                            view = zoom,
                            gestureZoom = sample.gestureZoom,
                            panX = sample.panX,
                            panY = sample.panY,
                            fingersX = sample.fingersX,
                            fingersY = sample.fingersY,
                            width = sample.width,
                            height = sample.height,
                        )
                    },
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
                start0 = center - Offset(40f, 0f),
                end0 = center - Offset(160f, 0f),
                start1 = center + Offset(40f, 0f),
                end1 = center + Offset(160f, 0f),
                durationMillis = 200,
            )
        }
        compose.waitForIdle()

        assertTrue("the pinch should magnify the picture, not ignore it", zoom.scale > 1f)
        assertEquals("the button under the fingers must not be pressed", 0, presses)
    }

    private companion object {
        const val BUTTON = "control-button"
    }
}
