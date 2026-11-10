package com.ping.sms.ui.photo

import kotlin.math.max
import kotlin.math.min

/** What a picture is edited for: the user's own profile picture, or the picture of a business sender (used for all its messages). */
sealed interface PhotoTarget {
    data object Profile : PhotoTarget
    data class Business(val key: String, val name: String) : PhotoTarget
}

/**
 * The geometry of `PhotoCropper` in ProfilePhotoEditor.tsx: the photo always covers the circular guide (except business logos, which may
 * be zoomed out to 0.4 and then sit on white). Lengths are in the same unit (screen pixels); the editor works in px.
 */
object PhotoCropMath {
    const val Output = 256
    const val MaxZoom = 4f
    const val BusinessMinZoom = 0.4f

    fun minZoom(allowZoomOut: Boolean) = if (allowZoomOut) BusinessMinZoom else 1f
    fun clampZoom(zoom: Float, allowZoomOut: Boolean) = zoom.coerceIn(minZoom(allowZoomOut), MaxZoom)

    /** Side of the square crop area in dp: `max(220, min(320, windowWidth - 64))` */
    fun boxSizeDp(windowWidthDp: Float) = max(220f, min(320f, windowWidthDp - 64f))

    /** Width and height of the photo as shown (a quarter turn swaps them). */
    fun shown(width: Int, height: Int, rotation: Int): Pair<Int, Int> = if (rotation % 180 != 0) height to width else width to height

    /** Screen pixels per photo pixel. */
    fun scale(size: Float, shownW: Int, shownH: Int, zoom: Float) = size / min(shownW, shownH) * zoom

    fun maxOffset(shownLength: Int, scale: Float, size: Float) = max(0f, (shownLength * scale - size) / 2f)
    fun clampOffset(v: Float, max: Float) = v.coerceIn(-max, max)

    fun rotateLeft(r: Int) = (r + 270) % 360
    fun rotateRight(r: Int) = (r + 90) % 360

    /** Old pinch: the zoom at the start of the pinch times the change of the distance between the two fingers. */
    fun pinchZoom(startZoom: Float, startDistance: Float, distance: Float, allowZoomOut: Boolean) =
        clampZoom(startZoom * (distance / max(startDistance, 1f)), allowZoomOut)

    /** The zoom slider works in whole percent. */
    fun zoomPercent(zoom: Float) = Math.round(zoom * 100)
    fun percentToZoom(p: Int) = p / 100f
}
