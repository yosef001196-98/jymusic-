package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark2
import com.example.ui.theme.SurfaceDark3
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val COVER_OUTPUT_PX = 512
private const val COVER_DECODE_MAX_PX = 1600

/**
 * Square crop for a picked cover picture.
 *
 * The preview is a fixed square that the picture fills; pinch zooms, drag moves it. Whatever the
 * square shows is exactly what gets cropped, because the drawing and the crop both go through
 * [coverFrame]. Saves a 512px square JPEG through [onCropped] so the file stays small.
 */
@Composable
fun CoverCropDialog(
    source: Uri,
    onDismiss: () -> Unit,
    onCropped: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var bitmap by remember(source) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(source) { mutableStateOf(false) }
    var scale by remember(source) { mutableStateOf(1f) }
    var offset by remember(source) { mutableStateOf(Offset.Zero) }
    var saving by remember(source) { mutableStateOf(false) }

    val previewSize = 300.dp
    val previewPx = with(density) { previewSize.toPx() }

    LaunchedEffect(source) {
        val loaded = withContext(Dispatchers.IO) { decodeCover(context, source) }
        if (loaded == null) failed = true else bitmap = loaded
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SurfaceDark2,
            border = androidx.compose.foundation.BorderStroke(1.dp, SurfaceBorder),
            modifier = Modifier.fillMaxWidth().testTag("cover_crop_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Crop cover",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)
                )

                Box(
                    modifier = Modifier
                        .size(previewSize)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceDark3),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = bitmap
                    if (bmp == null) {
                        if (failed) {
                            Text("Could not open that picture", color = TextSecondary, fontSize = 13.sp)
                        } else {
                            CircularProgressIndicator(color = BrandGreen, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                        }
                    } else {
                        val image = remember(bmp) { bmp.asImageBitmap() }
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(bmp, previewPx) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                        val frame = coverFrame(previewPx, bmp.width, bmp.height, nextScale, Offset.Zero)
                                        val maxX = ((frame.width - previewPx) / 2f).coerceAtLeast(0f)
                                        val maxY = ((frame.height - previewPx) / 2f).coerceAtLeast(0f)
                                        scale = nextScale
                                        offset = Offset(
                                            (offset.x + pan.x).coerceIn(-maxX, maxX),
                                            (offset.y + pan.y).coerceIn(-maxY, maxY)
                                        )
                                    }
                                }
                        ) {
                            val frame = coverFrame(size.width, bmp.width, bmp.height, scale, offset)
                            drawImage(
                                image = image,
                                dstOffset = IntOffset(frame.left.roundToInt(), frame.top.roundToInt()),
                                dstSize = IntSize(frame.width.roundToInt(), frame.height.roundToInt()),
                                filterQuality = FilterQuality.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Pinch to zoom, drag to move",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val bmp = bitmap ?: return@Button
                            if (saving) return@Button
                            saving = true
                            scope.launch {
                                val square = withContext(Dispatchers.Default) {
                                    cropCoverSquare(bmp, previewPx, scale, offset)
                                }
                                saving = false
                                onCropped(square)
                            }
                        },
                        enabled = bitmap != null && !saving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandGreen,
                            contentColor = PitchBlack
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(if (saving) "Saving..." else "Use photo", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** Where the picture sits inside the square, in preview pixels. Offset is measured from center. */
private data class CoverFrame(val left: Float, val top: Float, val width: Float, val height: Float)

private fun coverFrame(previewPx: Float, bitmapWidth: Int, bitmapHeight: Int, scale: Float, offset: Offset): CoverFrame {
    val shortest = minOf(bitmapWidth, bitmapHeight).toFloat().coerceAtLeast(1f)
    val perBitmapPixel = (previewPx / shortest) * scale
    val width = bitmapWidth * perBitmapPixel
    val height = bitmapHeight * perBitmapPixel
    val left = ((previewPx - width) / 2f) + offset.x
    val top = ((previewPx - height) / 2f) + offset.y
    return CoverFrame(
        left = left.coerceIn(previewPx - width, 0f),
        top = top.coerceIn(previewPx - height, 0f),
        width = width,
        height = height
    )
}

/** Cuts the square the preview shows and scales it to a small square bitmap. */
private fun cropCoverSquare(bitmap: Bitmap, previewPx: Float, scale: Float, offset: Offset): Bitmap {
    val frame = coverFrame(previewPx, bitmap.width, bitmap.height, scale, offset)
    val perBitmapPixel = frame.width / bitmap.width
    val side = (previewPx / perBitmapPixel).roundToInt()
        .coerceIn(1, minOf(bitmap.width, bitmap.height))
    val x = ((0f - frame.left) / perBitmapPixel).roundToInt().coerceIn(0, bitmap.width - side)
    val y = ((0f - frame.top) / perBitmapPixel).roundToInt().coerceIn(0, bitmap.height - side)
    val cut = Bitmap.createBitmap(bitmap, x, y, side, side)
    return Bitmap.createScaledBitmap(cut, COVER_OUTPUT_PX, COVER_OUTPUT_PX, true)
}

private fun decodeCover(context: Context, uri: Uri): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        decodeWithImageDecoder(context, uri)
    } else {
        decodeWithBitmapFactory(context, uri)
    }
}.getOrNull()

@RequiresApi(Build.VERSION_CODES.P)
private fun decodeWithImageDecoder(context: Context, uri: Uri): Bitmap {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        val longest = maxOf(width, height)
        if (longest > COVER_DECODE_MAX_PX) {
            val ratio = COVER_DECODE_MAX_PX.toFloat() / longest
            decoder.setTargetSize(
                (width * ratio).roundToInt().coerceAtLeast(1),
                (height * ratio).roundToInt().coerceAtLeast(1)
            )
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}

private fun decodeWithBitmapFactory(context: Context, uri: Uri): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > COVER_DECODE_MAX_PX) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}
