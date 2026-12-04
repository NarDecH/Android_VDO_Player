package com.nardech.vdoplayer.ui.player

/**
 * Where the picture sits inside the player once it has been pinched.
 *
 * [scale] multiplies the picture around the middle of the view, and [panX] / [panY] are the
 * pixels it has been moved by from there: at 1× with no pan it is exactly the frame the
 * aspect mode laid out.
 *
 * Public because [PlayerScreen] takes it as a parameter; the arithmetic that makes one
 * stays inside [PlayerZoomPolicy].
 */
data class VideoZoom(
    val scale: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
)

/**
 * The arithmetic behind pinch-to-zoom, kept apart from the gesture so it can be pinned by a
 * JVM test rather than by an emulator run.
 *
 * A pinch is anchored to the fingers. The point of the picture between them is the point
 * that grows, so a detail pinched at the edge of a frame comes to the middle of the screen
 * instead of sliding further out — which is the whole reason someone pinches at the edge.
 * The layer scales about its own middle, so holding that point still means moving the
 * picture by the distance the new scale opens up on the far side of it; the travel of the
 * fingers themselves is added on top. The picture never shrinks below the fit it opened at
 * and never grows past [MAX_SCALE], and the pan is clamped so that the edge of the picture
 * cannot be dragged inside the screen and leave a band of nothing beside it.
 */
internal object PlayerZoomPolicy {

    /** The fit the screen opens with; zooming out further is not a pinch. */
    const val MIN_SCALE = 1f

    /**
     * Three times is roughly where a 1080p frame stops showing more detail and starts
     * showing its own pixels, and it is still a transform one TextureView composites.
     */
    const val MAX_SCALE = 3f

    /** No zoom: the fit, with nothing panned away from the middle. */
    val IDLE = VideoZoom()

    /**
     * One step of a pinch.
     *
     * [view] is where the picture is now, [gestureZoom] and the [panX] / [panY] are what the
     * fingers did, and [fingersX] / [fingersY] is where they were *before* the step — the
     * pan is measured from there, so taking the point after the step would count it twice.
     */
    fun pinch(
        view: VideoZoom,
        gestureZoom: Float,
        panX: Float,
        panY: Float,
        fingersX: Float,
        fingersY: Float,
        width: Float,
        height: Float,
    ): VideoZoom {
        val scale = (view.scale * gestureZoom).coerceIn(MIN_SCALE, MAX_SCALE)
        // Back at the fit the whole picture is on screen, so there is nothing left to pan:
        // the offsets go rather than stay to pull an edge inwards.
        if (scale <= MIN_SCALE) return IDLE
        val halfWidth = width / 2f
        val halfHeight = height / 2f
        // The gesture may have asked for more scale than the limit allows; the picture then
        // moves by the ratio it actually took, not by the one the fingers asked for.
        val ratio = scale / view.scale
        val anchorX = fingersX - halfWidth
        val anchorY = fingersY - halfHeight
        val keptX = anchorX - (anchorX - view.panX) * ratio
        val keptY = anchorY - (anchorY - view.panY) * ratio
        val limitX = (scale - MIN_SCALE) * halfWidth
        val limitY = (scale - MIN_SCALE) * halfHeight
        return VideoZoom(
            scale = scale,
            panX = (keptX + panX).coerceIn(-limitX, limitX),
            panY = (keptY + panY).coerceIn(-limitY, limitY),
        )
    }
}
