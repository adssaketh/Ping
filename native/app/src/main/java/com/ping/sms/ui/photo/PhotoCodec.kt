package com.ping.sms.ui.photo

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Reads picked photos and writes the saved JPEGs (`fileToSourceDataUrl` in profilePhoto.ts and the `save` of PhotoCropper). */
object PhotoCodec {
    const val SourceMaxSide = 1024

    /** Longest side 1024 px at most, never enlarged. */
    fun sourceSize(w: Int, h: Int, maxSide: Int = SourceMaxSide): Pair<Int, Int> {
        val scale = min(1f, maxSide.toFloat() / max(w, h))
        return max(1, (w * scale).roundToInt()) to max(1, (h * scale).roundToInt())
    }

    /** The picked photo, shrunk (EXIF rotation applied), on white, as a JPEG (quality 85): small enough to keep for later edits. */
    fun prepareSource(resolver: ContentResolver, uri: Uri): ByteArray {
        val decoded = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val (w, h) = sourceSize(info.size.width, info.size.height)
            decoder.setTargetSize(w, h)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        return jpeg(onWhite(decoded), 85)
    }

    fun decode(bytes: ByteArray): Bitmap? = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

    private fun onWhite(src: Bitmap): Bitmap = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888).also {
        Canvas(it).apply { drawColor(Color.WHITE); drawBitmap(src, 0f, 0f, null) }
    }

    fun jpeg(bitmap: Bitmap, quality: Int): ByteArray = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()

    /**
     * The saved picture: 256 x 256 on white, the photo moved by (x, y) screen pixels, turned and scaled exactly like on screen.
     * [size] is the side of the crop area on screen (px), so offsets and scale convert with `k = 256 / size`.
     */
    fun crop(src: Bitmap, size: Float, scale: Float, rotation: Int, x: Float, y: Float): ByteArray {
        val out = Bitmap.createBitmap(PhotoCropMath.Output, PhotoCropMath.Output, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val k = PhotoCropMath.Output / size
        canvas.translate(PhotoCropMath.Output / 2f, PhotoCropMath.Output / 2f)
        canvas.translate(x * k, y * k)
        canvas.rotate(rotation.toFloat())
        canvas.scale(scale * k, scale * k)
        canvas.drawBitmap(src, -src.width / 2f, -src.height / 2f, Paint(Paint.FILTER_BITMAP_FLAG))
        return jpeg(out, 88)
    }
}
