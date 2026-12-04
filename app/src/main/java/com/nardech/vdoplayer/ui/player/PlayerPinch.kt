package com.nardech.vdoplayer.ui.player

import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * One frame of a two-finger gesture: what the fingers did and where they were.
 *
 * Kept as a value rather than passed on as six loose arguments, so the gesture can be
 * moved — or driven by a test — without the shape of everything around it changing.
 */
internal data class PinchSample(
    val gestureZoom: Float,
    val panX: Float,
    val panY: Float,
    /** Where the fingers were *before* this step; the pan is measured from there. */
    val fingersX: Float,
    val fingersY: Float,
    val width: Float,
    val height: Float,
)

/**
 * Reads two-finger gestures over the whole of what this is applied to, on the Initial pass,
 * and consumes the events of a pinch.
 *
 * It belongs on the player screen rather than on the picture, because the rest of the
 * player is drawn on top of the video: the control bar, the hint cards and the seek bar are
 * ordinary composables above it, so a touch that lands on one of them never reaches the
 * layer underneath. Being asked first, at the Initial pass, is what lets a pinch be made
 * anywhere on the screen — and consuming it is what stops a button from reading two fingers
 * as a press of its own, or the drag layer from reading them as a seek.
 *
 * One finger is left alone entirely: that is the drag and tap behaviour below, and only a
 * second finger turns the gesture into a pinch.
 */
internal fun Modifier.playerPinch(
    enabled: Boolean,
    onPinch: (PinchSample) -> Unit,
): Modifier {
    if (!enabled) return this
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } < 2) continue
                val fingers = event.calculateCentroid(useCurrent = false)
                if (fingers == Offset.Unspecified) continue
                val pan = event.calculatePan()
                onPinch(
                    PinchSample(
                        gestureZoom = event.calculateZoom(),
                        panX = pan.x,
                        panY = pan.y,
                        fingersX = fingers.x,
                        fingersY = fingers.y,
                        width = size.width.toFloat(),
                        height = size.height.toFloat(),
                    ),
                )
                event.changes.forEach { it.consume() }
            }
        }
    }
}
