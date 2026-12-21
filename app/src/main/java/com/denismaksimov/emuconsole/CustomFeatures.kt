package com.denismaksimov.emuconsole

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Build
import android.widget.ImageView
import android.widget.VideoView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

enum class ExtraWallpaperStyle(val title: String) {
    NONE("Стандартный режим из базы"),
    MATRIX_RAIN("Матрица (Matrix Rain)"),
    PS_SYMBOLS("Фигуры PlayStation (△ ○ × □)"),
    PULSE_WAVES("Пульс-волны")
}

@Composable
fun rememberRainbowAccent(enabled: Boolean, baseColor: Color): Color {
    if (!enabled) return baseColor
    val infinite = rememberInfiniteTransition(label = "chroma")
    val hue by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart),
        label = "chromaHue"
    )
    return Color.hsv(hue, 0.85f, 1f)
}

@Composable
fun ExtraLiveWallpaperLayer(style: ExtraWallpaperStyle, accentColor: Color) {
    if (style == ExtraWallpaperStyle.NONE) return
    val infinite = rememberInfiniteTransition(label = "extraBg")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "extraPhase"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        when (style) {
            ExtraWallpaperStyle.MATRIX_RAIN -> {
                val cols = 22
                val stepX = w / cols
                for (c in 0 until cols) {
                    val speed = 1f + (c % 4) * 0.35f
                    val headY = ((phase / (2 * Math.PI).toFloat()) * h * speed + c * 97f) % h
                    for (t in 0..6) {
                        val y = (headY - t * 22.dp.toPx() + h) % h
                        drawCircle(
                            color = accentColor.copy(alpha = (0.32f - t * 0.045f).coerceAtLeast(0.03f)),
                            radius = 3.dp.toPx(),
                            center = Offset(c * stepX + stepX / 2f, y)
                        )
                    }
                }
            }
            ExtraWallpaperStyle.PS_SYMBOLS -> {
                for (i in 0 until 14) {
                    val cx = ((i * 173f + phase * 30f) % w)
                    val cy = ((i * 119f + sin(phase + i) * 40f + h) % h)
                    val r = 14.dp.toPx()
                    val col = accentColor.copy(alpha = 0.22f)
                    rotate(degrees = (phase * 40f + i * 25f) % 360f, pivot = Offset(cx, cy)) {
                        when (i % 4) {
                            0 -> drawCircle(col, r, Offset(cx, cy), style = Stroke(2.dp.toPx()))
                            1 -> {
                                drawLine(col, Offset(cx - r, cy - r), Offset(cx + r, cy + r), 2.dp.toPx())
                                drawLine(col, Offset(cx + r, cy - r), Offset(cx - r, cy + r), 2.dp.toPx())
                            }
                            2 -> drawRect(col, Offset(cx - r, cy - r), androidx.compose.ui.geometry.Size(r * 2, r * 2), style = Stroke(2.dp.toPx()))
                            3 -> {
                                val p = Path().apply {
                                    moveTo(cx, cy - r)
                                    lineTo(cx + r, cy + r)
                                    lineTo(cx - r, cy + r)
                                    close()
                                }
                                drawPath(p, col, style = Stroke(2.dp.toPx()))
                            }
                        }
                    }
                }
            }
            ExtraWallpaperStyle.PULSE_WAVES -> {
                for (ring in 1..4) {
                    val radius = (((phase / (2 * Math.PI).toFloat()) + ring * 0.25f) % 1f) * (w * 0.65f)
                    val alpha = (1f - radius / (w * 0.65f)) * 0.28f
                    drawCircle(
                        color = accentColor.copy(alpha = alpha.coerceIn(0f, 0.3f)),
                        radius = radius,
                        center = Offset(w / 2f, h / 2f),
                        style = Stroke(2.5.dp.toPx())
                    )
                }
            }
            ExtraWallpaperStyle.NONE -> {}
        }
    }
}

@Composable
fun MediaWallpaperView(path: String?, type: String, dimAlpha: Float) {
    if (path == null || type == "none") return
    val file = remember(path) { File(path) }
    if (!file.exists()) return

    Box(modifier = Modifier.fillMaxSize()) {
        if (type == "video") {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoPath(file.absolutePath)
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            mp.setVolume(0f, 0f)
                            start()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (type == "gif" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        runCatching {
                            val source = ImageDecoder.createSource(file)
                            val drawable = ImageDecoder.decodeDrawable(source)
                            setImageDrawable(drawable)
                            (drawable as? AnimatedImageDrawable)?.start()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = dimAlpha))
        )
    }
}

fun saveCustomMediaFile(context: Context, uri: Uri): Triple<String, String, ImageBitmap?>? {
    return runCatching {
        val mime = context.contentResolver.getType(uri) ?: ""
        val isVideo = mime.startsWith("video/")
        val isGif = mime.contains("gif")
        val ext = when {
            isVideo -> "mp4"
            isGif -> "gif"
            else -> "png"
        }
        val target = File(context.filesDir, "emo_live_bg.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        }
        when {
            isVideo -> Triple(target.absolutePath, "video", null)
            isGif -> Triple(target.absolutePath, "gif", null)
            else -> {
                val bmp = BitmapFactory.decodeFile(target.absolutePath)?.asImageBitmap()
                Triple(target.absolutePath, "image", bmp)
            }
        }
    }.getOrNull()
}

@Composable
fun CustomAccentControls(
    useCustomAccent: Boolean,
    onToggleCustom: (Boolean) -> Unit,
    hue: Float,
    onHueChange: (Float) -> Unit,
    rainbowEnabled: Boolean,
    onToggleRainbow: (Boolean) -> Unit,
    textColor: Color
) {
    val previewColor = Color.hsv(hue, 0.85f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Кастомная подсветка и RGB", color = previewColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onToggleCustom(!useCustomAccent) },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Свой оттенок (RGB-ползунок)", color = textColor, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
            Switch(checked = useCustomAccent, onCheckedChange = null)
        }
        if (useCustomAccent) {
            Slider(
                value = hue,
                onValueChange = onHueChange,
                valueRange = 0f..360f,
                colors = SliderDefaults.colors(thumbColor = previewColor, activeTrackColor = previewColor)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onToggleRainbow(!rainbowEnabled) },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Радужная RGB-рамка (Chroma)", color = textColor, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
            Switch(checked = rainbowEnabled, onCheckedChange = null)
        }
    }
}
