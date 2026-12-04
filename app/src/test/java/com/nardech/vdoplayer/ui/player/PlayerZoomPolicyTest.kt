package com.nardech.vdoplayer.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A pinch has to magnify the point between the fingers, not the middle of the screen: the
 * detail pinched at the edge of a frame is the reason the viewer pinched at all, and a zoom
 * about the middle would push it further out. The rules are pure arithmetic, so they are
 * pinned here instead of on an emulator.
 */
class PlayerZoomPolicyTest {

    private val width = 1_000f
    private val height = 600f

    /** Where a point of the picture ends up on screen, in view coordinates. */
    private fun screenX(zoom: VideoZoom, layerX: Float): Float =
        width / 2f + zoom.scale * layerX + zoom.panX

    private fun screenY(zoom: VideoZoom, layerY: Float): Float =
        height / 2f + zoom.scale * layerY + zoom.panY

    private fun pinch(
        view: VideoZoom = PlayerZoomPolicy.IDLE,
        gestureZoom: Float,
        panX: Float = 0f,
        panY: Float = 0f,
        fingersX: Float,
        fingersY: Float,
    ): VideoZoom =
        PlayerZoomPolicy.pinch(
            view = view,
            gestureZoom = gestureZoom,
            panX = panX,
            panY = panY,
            fingersX = fingersX,
            fingersY = fingersY,
            width = width,
            height = height,
        )

    @Test
    fun `a pinch over the middle magnifies without moving the picture`() {
        val zoom = pinch(gestureZoom = 2f, fingersX = width / 2f, fingersY = height / 2f)

        assertEquals(2f, zoom.scale, 0.001f)
        assertEquals(0f, zoom.panX, 0.001f)
        assertEquals(0f, zoom.panY, 0.001f)
    }

    @Test
    fun `the point between the fingers stays under them`() {
        val fingersX = 900f
        val fingersY = 100f
        val zoom = pinch(gestureZoom = 2f, fingersX = fingersX, fingersY = fingersY)

        // The picture point that was under the fingers before the pinch: the layer is at
        // 1× with no pan, so it is the finger position measured from the middle.
        val layerX = fingersX - width / 2f
        val layerY = fingersY - height / 2f
        assertEquals(fingersX, screenX(zoom, layerX), 0.001f)
        assertEquals(fingersY, screenY(zoom, layerY), 0.001f)
    }

    @Test
    fun `a second pinch keeps the same point under the fingers`() {
        val fingersX = 900f
        val fingersY = 100f
        val first = pinch(gestureZoom = 2f, fingersX = fingersX, fingersY = fingersY)
        val second = pinch(first, gestureZoom = 1.5f, fingersX = fingersX, fingersY = fingersY)

        val layerX = fingersX - width / 2f
        val layerY = fingersY - height / 2f
        assertEquals(3f, second.scale, 0.001f)
        assertEquals(fingersX, screenX(second, layerX), 0.001f)
        assertEquals(fingersY, screenY(second, layerY), 0.001f)
    }

    @Test
    fun `the scale stops at the limit it promises`() {
        val zoom = pinch(
            view = VideoZoom(scale = 2.5f),
            gestureZoom = 4f,
            fingersX = width / 2f,
            fingersY = height / 2f,
        )

        assertEquals(PlayerZoomPolicy.MAX_SCALE, zoom.scale, 0.001f)
    }

    @Test
    fun `dragging two fingers moves the picture with them`() {
        val zoom = pinch(
            view = VideoZoom(scale = 2f),
            gestureZoom = 1f,
            panX = 100f,
            panY = -40f,
            fingersX = width / 2f,
            fingersY = height / 2f,
        )

        assertEquals(100f, zoom.panX, 0.001f)
        assertEquals(-40f, zoom.panY, 0.001f)
    }

    @Test
    fun `the picture cannot be pulled off its own edge`() {
        val zoom = pinch(
            view = VideoZoom(scale = 2f),
            gestureZoom = 1f,
            panX = 10_000f,
            panY = -10_000f,
            fingersX = width / 2f,
            fingersY = height / 2f,
        )

        // At 2× half of the picture waits on each side, which is how far it may travel.
        assertEquals(500f, zoom.panX, 0.001f)
        assertEquals(-300f, zoom.panY, 0.001f)
    }

    @Test
    fun `pinching back to the fit drops the pan`() {
        val back = pinch(
            view = VideoZoom(scale = 2f, panX = 300f, panY = -120f),
            gestureZoom = 0.2f,
            fingersX = 100f,
            fingersY = 120f,
        )

        assertEquals(PlayerZoomPolicy.IDLE, back)
    }
}
