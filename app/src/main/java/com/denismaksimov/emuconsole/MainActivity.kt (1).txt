package com.denismaksimov.emuconsole

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.SoundPool
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * EMO Launcher — Phase 2 Starter Template (MainActivity.kt)
 *
 * Включает:
 * 1. Звуки и виброотклик (SoundPool + HapticFeedback) с тумблерами.
 * 2. RGB-подсветку (Chroma Wave, Breath, Static) с ползунками скорости/яркости
 *    и автоотключением при заряде <= 15%.
 * 3. Выбор своих живых обоев (MP4/GIF/изображение из памяти устройства).
 * 4. Заглушку под сохранение пасхалок (Konami -> Matrix Zero, 7 тапов -> Retro Legend).
 */

enum class RgbPreset(val title: String) {
    CHROMA_WAVE("Chroma Wave"),
    BREATH("Breath"),
    REACTIVE("Reactive")
}

data class LauncherSettings(
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val rgbEnabled: Boolean = true,
    val rgbPreset: RgbPreset = RgbPreset.CHROMA_WAVE,
    val rgbSpeedMs: Int = 2400,
    val rgbBrightness: Float = 0.85f,
    val batterySaverAt15: Boolean = true,
    val wallpaperUri: Uri? = null
)

class MainActivity : ComponentActivity() {

    private var soundPool: SoundPool? = null
    private var clickSoundId: Int = 0
    private var launchSoundId: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(audioAttributes)
            .build()

        // TODO: Подключи свои файлы в res/raw/ui_click.ogg и res/raw/ui_launch.ogg
        // clickSoundId = soundPool?.load(this, R.raw.ui_click, 1) ?: 0
        // launchSoundId = soundPool?.load(this, R.raw.ui_launch, 1) ?: 0

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val context = LocalContext.current
                val batteryLevel = rememberBatteryLevel(context)

                EmoLauncherRoot(
                    batteryLevel = batteryLevel,
                    onPlayClick = {
                        if (clickSoundId != 0) {
                            soundPool?.play(clickSoundId, 0.7f, 0.7f, 1, 0, 1f)
                        }
                    },
                    onPlayLaunch = {
                        if (launchSoundId != 0) {
                            soundPool?.play(launchSoundId, 0.9f, 0.9f, 1, 0, 1f)
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        soundPool?.release()
        soundPool = null
        super.onDestroy()
    }
}

@Composable
private fun rememberBatteryLevel(context: Context): Int {
    var level by remember { mutableIntStateOf(100) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val rawLevel = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                if (rawLevel >= 0 && scale > 0) {
                    level = (rawLevel * 100) / scale
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val initial = context.registerReceiver(receiver, filter)
        initial?.let { receiver.onReceive(context, it) }
        onDispose { context.unregisterReceiver(receiver) }
    }
    return level
}

@Composable
fun EmoLauncherRoot(
    batteryLevel: Int,
    onPlayClick: () -> Unit,
    onPlayLaunch: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var settings by remember { mutableStateOf(LauncherSettings()) }
    var avatarTaps by remember { mutableIntStateOf(0) }
    var retroLegendUnlocked by remember { mutableStateOf(false) }

    val isLowBatteryOff = settings.batterySaverAt15 && batteryLevel <= 15
    val activeRgb = settings.rgbEnabled && !isLowBatteryOff

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            settings = settings.copy(wallpaperUri = uri)
        }
    }

    val rgbColor = rememberRgbColor(
        enabled = activeRgb,
        preset = settings.rgbPreset,
        durationMs = settings.rgbSpeedMs,
        brightness = settings.rgbBrightness
    )

    fun triggerFeedback(isLaunch: Boolean = false) {
        if (settings.hapticsEnabled) {
            haptic.performHapticFeedback(
                if (isLaunch) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
        if (settings.soundEnabled) {
            if (isLaunch) onPlayLaunch() else onPlayClick()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10))
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Верхняя панель + пасхалка (7 тапов по аватару -> Retro Legend)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (retroLegendUnlocked) "EMO • RETRO LEGEND" else "EMO LAUNCHER",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1A1F2B))
                        .border(2.dp, rgbColor, RoundedCornerShape(12.dp))
                        .clickable {
                            triggerFeedback()
                            avatarTaps++
                            if (avatarTaps >= 7) {
                                retroLegendUnlocked = true
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("E", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            // Карточка активной игры с RGB-рамкой
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clickable { triggerFeedback(isLaunch = true) },
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF131722),
                border = BorderStroke(
                    width = if (activeRgb) 2.5.dp else 1.dp,
                    brush = Brush.linearGradient(
                        listOf(rgbColor, rgbColor.copy(alpha = 0.35f))
                    )
                )
            ) {
                Box(modifier = Modifier.padding(20.dp)) {
                    Column(modifier = Modifier.align(Alignment.BottomStart)) {
                        Text(
                            text = "DEMO CONSOLE CARD",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = if (isLowBatteryOff) "RGB off (battery $batteryLevel%)"
                            else "Battery: $batteryLevel% • ${settings.rgbPreset.title}",
                            color = Color(0xFF9AA4B2),
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Настройки Phase 2
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF12151E)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingSwitch("Звук меню", settings.soundEnabled) {
                        settings = settings.copy(soundEnabled = it)
                        if (it) onPlayClick()
                    }
                    SettingSwitch("Виброотклик", settings.hapticsEnabled) {
                        settings = settings.copy(hapticsEnabled = it)
                    }
                    SettingSwitch("RGB-подсветка", settings.rgbEnabled) {
                        settings = settings.copy(rgbEnabled = it)
                        triggerFeedback()
                    }
                    SettingSwitch("Отключать RGB на ≤15%", settings.batterySaverAt15) {
                        settings = settings.copy(batterySaverAt15 = it)
                    }

                    Text(
                        text = "Яркость RGB: ${(settings.rgbBrightness * 100).toInt()}%",
                        color = Color(0xFFCBD5E1),
                        fontSize = 13.sp
                    )
                    Slider(
                        value = settings.rgbBrightness,
                        onValueChange = { settings = settings.copy(rgbBrightness = it) },
                        valueRange = 0.1f..1f
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RgbPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.rgbPreset == preset,
                                onClick = {
                                    settings = settings.copy(rgbPreset = preset)
                                    triggerFeedback()
                                },
                                label = { Text(preset.title, fontSize = 12.sp) }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            triggerFeedback()
                            wallpaperPicker.launch(arrayOf("image/*", "video/mp4"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (settings.wallpaperUri == null) "Выбрать обои (MP4/GIF/IMG)"
                            else "Обои выбраны ✓ (изменить)"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun rememberRgbColor(
    enabled: Boolean,
    preset: RgbPreset,
    durationMs: Int,
    brightness: Float
): Color {
    if (!enabled) return Color(0xFF2B3242)

    val transition = rememberInfiniteTransition(label = "rgb")
    val color by transition.animateColor(
        initialValue = when (preset) {
            RgbPreset.CHROMA_WAVE -> Color(0xFF00E5FF)
            RgbPreset.BREATH -> Color(0xFF7C4DFF)
            RgbPreset.REACTIVE -> Color(0xFF00E676)
        },
        targetValue = when (preset) {
            RgbPreset.CHROMA_WAVE -> Color(0xFFFF00E5)
            RgbPreset.BREATH -> Color(0xFF1A1F2B)
            RgbPreset.REACTIVE -> Color(0xFFFF9100)
        },
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rgbColor"
    )
    return color.copy(alpha = brightness.coerceIn(0.1f, 1f))
}
