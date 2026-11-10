package com.ping.sms.ui.photo

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.AppGraph
import com.ping.sms.data.db.PictureEntity
import com.ping.sms.data.db.PictureKind
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.nav.BackLayer
import com.ping.sms.ui.settings.PingSlider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.ImageBitmap

/** Lives once in the app (`profilePhotoEditor.ts`): any screen asks it to pick or edit a picture. */
class PhotoEditorState {
    internal var pickFor by mutableStateOf<PhotoTarget?>(null)
    internal var editFor by mutableStateOf<PhotoTarget?>(null)

    /** Pick a new photo from the phone, then edit it. */
    fun choose(target: PhotoTarget = PhotoTarget.Profile) { pickFor = target }

    /** Edit the current photo again (falls back to picking one when there is none). */
    fun edit(target: PhotoTarget = PhotoTarget.Profile) { editFor = target }
}

val LocalPhotoEditor = compositionLocalOf<PhotoEditorState?> { null }

private class Session(val target: PhotoTarget, val sourceBytes: ByteArray, val bitmap: android.graphics.Bitmap)

@Composable
fun PhotoEditorHost(graph: AppGraph, state: PhotoEditorState, toast: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf<Session?>(null) }
    var target by remember { mutableStateOf<PhotoTarget>(PhotoTarget.Profile) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { PhotoCodec.prepareSource(ctx.contentResolver, uri).let { b -> Triple(b, PhotoCodec.decode(b)!!, 0) } }
            }.onSuccess { (bytes, bmp, _) -> session = Session(target, bytes, bmp) }
                .onFailure { toast("Could not read that image") }
        }
    }
    LaunchedEffect(state.pickFor) {
        val t = state.pickFor ?: return@LaunchedEffect
        state.pickFor = null; target = t
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    LaunchedEffect(state.editFor) {
        val t = state.editFor ?: return@LaunchedEffect
        state.editFor = null; target = t
        val existing = withContext(Dispatchers.IO) {
            when (t) {
                is PhotoTarget.Business -> graph.db.pictures().get(PictureKind.BUSINESS, t.key)?.bytes
                PhotoTarget.Profile -> (graph.db.pictures().get(PictureKind.PROFILE_SOURCE, PictureKind.PROFILE_KEY) ?: graph.db.pictures().get(PictureKind.PROFILE, PictureKind.PROFILE_KEY))?.bytes
            }
        }
        val bmp = existing?.let { PhotoCodec.decode(it) }
        if (existing != null && bmp != null) session = Session(t, existing, bmp)
        else picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val s = session
    BackLayer(s != null, "photo") { session = null }
    if (s != null) {
        PhotoEditDialog(
            title = (s.target as? PhotoTarget.Business)?.let { "Picture for ${it.name}" } ?: "Edit picture",
            bitmap = s.bitmap, allowZoomOut = s.target is PhotoTarget.Business,
            onCancel = { session = null },
            onSave = { jpeg ->
                session = null
                scope.launch {
                    withContext(Dispatchers.IO) {
                        when (val t = s.target) {
                            is PhotoTarget.Business -> graph.db.pictures().put(PictureEntity(PictureKind.BUSINESS, t.key, null, "image/jpeg", jpeg))
                            PhotoTarget.Profile -> {
                                graph.db.pictures().put(PictureEntity(PictureKind.PROFILE, PictureKind.PROFILE_KEY, null, "image/jpeg", jpeg))
                                graph.db.pictures().put(PictureEntity(PictureKind.PROFILE_SOURCE, PictureKind.PROFILE_KEY, null, "image/jpeg", s.sourceBytes))
                            }
                        }
                    }
                    graph.photos.invalidate()
                }
            },
            cropToJpeg = { size, scale, rotation, x, y -> PhotoCodec.crop(s.bitmap, size, scale, rotation, x, y) },
        )
    }
}

/** Backdrop `bg-black/60`; the card is a bottom sheet (`rounded-t-[32px]`, a centred `max-w-sm` dialog from 640 dp). */
@Composable
private fun PhotoEditDialog(
    title: String, bitmap: android.graphics.Bitmap, allowZoomOut: Boolean,
    onCancel: () -> Unit, onSave: (ByteArray) -> Unit, cropToJpeg: (Float, Float, Int, Float, Float) -> ByteArray,
) {
    val c = PingTheme.colors
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, PingMotion.standard()) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val centered = maxWidth >= 640.dp
        val windowWidthDp = maxWidth.value
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = enter.value.coerceIn(0f, 1f) }.background(Color.Black.copy(alpha = 0.60f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onCancel),
        )
        Box(Modifier.fillMaxSize(), contentAlignment = if (centered) Alignment.Center else Alignment.BottomCenter) {
            val shape = if (centered) RoundedCornerShape(32.dp) else RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
            Column(
                Modifier.graphicsLayer { alpha = enter.value.coerceIn(0f, 1f); translationY = 80.dp.toPx() * (1f - enter.value) }
                    .then(if (centered) Modifier.widthIn(max = 384.dp) else Modifier.fillMaxWidth())
                    .cssShadow(shape, Shadows.X2l).clip(shape).background(c.card)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                    .navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PingText(title, 16f, c.strong, weight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 16.dp))
                PhotoCropper(bitmap, allowZoomOut, windowWidthDp, onCancel, onSave, cropToJpeg)
            }
        }
    }
}

/** Move, zoom and rotate the photo under a circular guide, then save (`PhotoCropper`). */
@Composable
private fun PhotoCropper(
    bitmap: android.graphics.Bitmap, allowZoomOut: Boolean, windowWidthDp: Float,
    onCancel: () -> Unit, onSave: (ByteArray) -> Unit, cropToJpeg: (Float, Float, Int, Float, Float) -> ByteArray,
) {
    val c = PingTheme.colors
    val density = LocalDensity.current
    val sizeDp = remember { PhotoCropMath.boxSizeDp(windowWidthDp) }
    val sizePx = with(density) { sizeDp.dp.toPx() }
    var zoom by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableIntStateOf(0) }
    var ox by remember { mutableFloatStateOf(0f) }
    var oy by remember { mutableFloatStateOf(0f) }
    val image = remember(bitmap) { bitmap.asImageBitmap() }

    val (shownW, shownH) = PhotoCropMath.shown(bitmap.width, bitmap.height, rotation)
    val scale = PhotoCropMath.scale(sizePx, shownW, shownH, zoom)
    val maxX = PhotoCropMath.maxOffset(shownW, scale, sizePx)
    val maxY = PhotoCropMath.maxOffset(shownH, scale, sizePx)
    val x = PhotoCropMath.clampOffset(ox, maxX)
    val y = PhotoCropMath.clampOffset(oy, maxY)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(sizeDp.dp).clip(RoundedCornerShape(28.dp)).background(if (allowZoomOut) Color.White else Color.Black)
                .pointerInput(allowZoomOut) {
                    // one finger moves, two fingers zoom (the zoom is relative to where the pinch started)
                    awaitEachGesture {
                        awaitFirstDown()
                        var startDistance = 0f; var startZoom = 1f
                        do {
                            val event = awaitPointerEvent()
                            val down = event.changes.filter { it.pressed }
                            if (down.size >= 2) {
                                val d = (down[0].position - down[1].position).getDistance().coerceAtLeast(1f)
                                if (startDistance == 0f) { startDistance = d; startZoom = zoom }
                                else zoom = PhotoCropMath.pinchZoom(startZoom, startDistance, d, allowZoomOut)
                            } else if (down.size == 1) {
                                startDistance = 0f
                                val delta = down[0].positionChange()
                                ox = x + delta.x; oy = y + delta.y
                            }
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            Canvas(Modifier.size(sizeDp.dp)) {
                withTransform({
                    translate(size.width / 2f + x, size.height / 2f + y)
                    rotate(rotation.toFloat(), Offset.Zero)
                    scale(scale, scale, Offset.Zero)
                }) { drawImage(image, Offset(-bitmap.width / 2f, -bitmap.height / 2f)) }
                // circular guide: inset 12 dp, everything outside it dimmed 50 %, a 2 dp ring at 80 % white
                val inset = 12.dp.toPx()
                val r = (size.width - 2 * inset) / 2f
                val dim = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                    addOval(androidx.compose.ui.geometry.Rect(Offset(size.width / 2f - r, size.height / 2f - r), androidx.compose.ui.geometry.Size(2 * r, 2 * r)))
                }
                drawPath(dim, Color.Black.copy(alpha = 0.5f))
                drawCircle(Color.White.copy(alpha = 0.8f), r, Offset(size.width / 2f, size.height / 2f), style = Stroke(2.dp.toPx()))
            }
        }

        Row(Modifier.padding(top = 20.dp).fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PingIcon(Lucide.ZoomOut, c.variant, 20.dp)
            PingSlider(
                PhotoCropMath.zoomPercent(zoom), PhotoCropMath.zoomPercent(PhotoCropMath.minZoom(allowZoomOut)), PhotoCropMath.zoomPercent(PhotoCropMath.MaxZoom),
                { zoom = PhotoCropMath.percentToZoom(it) }, Modifier.weight(1f),
            )
            PingIcon(Lucide.ZoomIn, c.variant, 20.dp)
        }

        val chip = if (c.isDark) c.slots.d3 else c.slots.surfaceHi
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundTool(Lucide.RotateCcw, chip) { rotation = PhotoCropMath.rotateLeft(rotation) }
            RoundTool(Lucide.RotateCw, chip) { rotation = PhotoCropMath.rotateRight(rotation) }
            val source = remember { MutableInteractionSource() }
            Box(
                Modifier.pressScale(source).clip(CircleShape).background(chip).clickable(interactionSource = source, indication = null) { zoom = 1f; rotation = 0; ox = 0f; oy = 0f }.padding(horizontal = 16.dp, vertical = 12.dp),
            ) { PingText("Reset", 12f, c.variant, weight = FontWeight.SemiBold) }
        }

        Row(Modifier.padding(top = 24.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val cancelSrc = remember { MutableInteractionSource() }
            Box(
                Modifier.weight(1f).pressScale(cancelSrc).clip(CircleShape).background(chip).clickable(interactionSource = cancelSrc, indication = null, onClick = onCancel).padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) { PingText("Cancel", 14f, c.variant, weight = FontWeight.SemiBold) }
            val saveSrc = remember { MutableInteractionSource() }
            Box(
                Modifier.weight(1f).pressScale(saveSrc).clip(CircleShape).background(if (c.isDark) c.slots.primaryLight else c.slots.primary)
                    .clickable(interactionSource = saveSrc, indication = null) { onSave(cropToJpeg(sizePx, scale, rotation, x, y)) }.padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) { PingText("Save", 14f, c.onAccent, weight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun RoundTool(icon: com.ping.sms.ui.icons.LucideIcon, bg: Color, onClick: () -> Unit) {
    val c = PingTheme.colors
    val source = remember { MutableInteractionSource() }
    Box(Modifier.pressScale(source).size(44.dp).clip(CircleShape).background(bg).clickable(interactionSource = source, indication = null, onClick = onClick), contentAlignment = Alignment.Center) {
        PingIcon(icon, c.variant, 20.dp)
    }
}
