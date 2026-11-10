package com.ping.sms.ui

import android.graphics.Bitmap
import android.graphics.Color
import com.ping.sms.ui.photo.PhotoCodec
import com.ping.sms.ui.photo.PhotoCropMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Geometry rules read from PhotoCropper (ProfilePhotoEditor.tsx) and the saved picture, on a synthetic image. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PhotoCropTest {
    @Test fun zoomLimits() {
        assertEquals(1f, PhotoCropMath.clampZoom(0.2f, false), 0f)
        assertEquals(0.4f, PhotoCropMath.clampZoom(0.2f, true), 0f)
        assertEquals(4f, PhotoCropMath.clampZoom(9f, true), 0f)
    }

    @Test fun boxSize() {
        assertEquals(220f, PhotoCropMath.boxSizeDp(250f), 0f)
        assertEquals(320f, PhotoCropMath.boxSizeDp(800f), 0f)
        assertEquals(348f - 64f, PhotoCropMath.boxSizeDp(348f), 0f)
    }

    @Test fun quarterTurnSwapsSides() {
        assertEquals(400 to 600, PhotoCropMath.shown(600, 400, 90))
        assertEquals(600 to 400, PhotoCropMath.shown(600, 400, 180))
    }

    @Test fun photoAlwaysCoversTheGuide() {
        val size = 300f
        val scale = PhotoCropMath.scale(size, 600, 400, 1f) // short side fits exactly
        assertEquals(0.75f, scale, 0f)
        assertEquals(0f, PhotoCropMath.maxOffset(400, scale, size), 0f)       // no vertical room
        assertEquals(75f, PhotoCropMath.maxOffset(600, scale, size), 0.001f)  // (600*0.75-300)/2
        assertEquals(75f, PhotoCropMath.clampOffset(500f, 75f), 0f)
        assertEquals(-75f, PhotoCropMath.clampOffset(-500f, 75f), 0f)
    }

    @Test fun zoomedOutLogoNeverNeedsRoomToMove() {
        val scale = PhotoCropMath.scale(300f, 400, 400, 0.4f)
        assertEquals(0f, PhotoCropMath.maxOffset(400, scale, 300f), 0f)
    }

    @Test fun rotationAndPinch() {
        assertEquals(270, PhotoCropMath.rotateLeft(0)); assertEquals(0, PhotoCropMath.rotateLeft(90)); assertEquals(90, PhotoCropMath.rotateRight(0)); assertEquals(0, PhotoCropMath.rotateRight(270))
        assertEquals(2f, PhotoCropMath.pinchZoom(1f, 100f, 200f, false), 0f)
        assertEquals(4f, PhotoCropMath.pinchZoom(2f, 100f, 900f, false), 0f)
        assertEquals(1f, PhotoCropMath.pinchZoom(1f, 100f, 10f, false), 0f)
        assertEquals(150, PhotoCropMath.zoomPercent(1.5f)); assertEquals(0.4f, PhotoCropMath.percentToZoom(40), 0f)
    }

    @Test fun sourceIsShrunkToLongestSide1024() {
        assertEquals(1024 to 512, PhotoCodec.sourceSize(4000, 2000))
        assertEquals(300 to 200, PhotoCodec.sourceSize(300, 200)) // never enlarged
    }

    private fun fill(w: Int, h: Int, color: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { it.eraseColor(color) }

    @Test fun savedPictureIs256SquareAndCoversWhenZoomedIn() {
        val red = fill(600, 400, Color.RED)
        val scale = PhotoCropMath.scale(300f, 600, 400, 1f)
        val out = PhotoCodec.decode(PhotoCodec.crop(red, 300f, scale, 0, 0f, 0f))
        assertNotNull(out)
        assertEquals(256, out!!.width); assertEquals(256, out.height)
        val px = out.getPixel(128, 128)
        assertTrue(Color.red(px) > 200 && Color.green(px) < 60)
        val corner = out.getPixel(2, 2) // the photo covers the whole square at zoom 1
        assertTrue(Color.red(corner) > 200 && Color.green(corner) < 60)
    }

    @Test fun zoomedOutLogoSitsOnWhite() {
        val red = fill(400, 400, Color.RED)
        val scale = PhotoCropMath.scale(300f, 400, 400, 0.4f)
        val out = PhotoCodec.decode(PhotoCodec.crop(red, 300f, scale, 0, 0f, 0f))!!
        val corner = out.getPixel(2, 2)
        assertTrue(Color.green(corner) > 230 && Color.blue(corner) > 230) // white around the logo
        val mid = out.getPixel(128, 128)
        assertTrue(Color.red(mid) > 200 && Color.green(mid) < 60)
    }

    @Test fun movingTheLogoMovesIt() {
        val red = fill(400, 400, Color.RED)
        val scale = PhotoCropMath.scale(300f, 400, 400, 0.4f)
        val out = PhotoCodec.decode(PhotoCodec.crop(red, 300f, scale, 0, 100f, 0f))!!
        // 100 px right on a 300 px box = 85 px right in the 256 px picture
        assertTrue(Color.green(out.getPixel(128 - 60, 128)) > 230)
        assertTrue(Color.green(out.getPixel(128 + 80, 128)) < 80)
    }
}
