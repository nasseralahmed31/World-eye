package com.eyeoftheworld.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eyeoftheworld.app.R
import com.eyeoftheworld.app.ui.theme.AbyssNavy
import com.eyeoftheworld.app.ui.theme.CyberEmerald
import com.eyeoftheworld.app.ui.theme.DeepVoid
import com.eyeoftheworld.app.ui.theme.GlassBorder
import com.eyeoftheworld.app.ui.theme.GlassCard
import com.eyeoftheworld.app.ui.theme.LaserCoral
import com.eyeoftheworld.app.ui.theme.MutedSlate
import com.eyeoftheworld.app.ui.theme.NeonCyan
import com.eyeoftheworld.app.ui.theme.SkyIce
import com.eyeoftheworld.app.vision.ScanLogEntry
import com.eyeoftheworld.app.vision.VisionSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisionSettingsSheet(
    settings: VisionSettings,
    onUpdateSettings: ((VisionSettings) -> VisionSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AbyssNavy,
        contentColor = SkyIce
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = NeonCyan)
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = SkyIce
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_settings_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق الإعدادات", tint = MutedSlate)
                }
            }

            Surface(
                color = GlassCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("عتبة حساسية الكشف", style = MaterialTheme.typography.bodyMedium, color = SkyIce)
                        Text(
                            "${(settings.confidenceThreshold * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan
                        )
                    }
                    Slider(
                        value = settings.confidenceThreshold,
                        onValueChange = { v -> onUpdateSettings { it.copy(confidenceThreshold = v) } },
                        valueRange = 0.25f..0.85f,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan
                        ),
                        modifier = Modifier.testTag("confidence_threshold_slider")
                    )
                }
            }

            SettingSwitchRow(
                title = "تحسين الحدود التلقائي بالحواف",
                subtitle = "شد الإطار الهندسي ليلتصق بحواف العنصر الفعلية",
                checked = settings.edgeRefinementEnabled,
                tag = "toggle_edge_refinement"
            ) { checked ->
                onUpdateSettings { it.copy(edgeRefinementEnabled = checked) }
            }

            SettingSwitchRow(
                title = "مضلع المحيط الهندسي (Silhouette)",
                subtitle = "استخراج محيط شعاعي من 16 نقطة حول كل عنصر",
                checked = settings.showContours,
                tag = "toggle_contours"
            ) { checked ->
                onUpdateSettings { it.copy(showContours = checked) }
            }

            SettingSwitchRow(
                title = "موجهات الحركة والسرعة",
                subtitle = "إظهار سهم اتجاه الحركة للأجسام المتحركة",
                checked = settings.showVelocityVectors,
                tag = "toggle_velocity"
            ) { checked ->
                onUpdateSettings { it.copy(showVelocityVectors = checked) }
            }

            SettingSwitchRow(
                title = "الرادار المصغر التكتيكي",
                subtitle = "عرض رادار مكاني دائري دائم في زاوية الشاشة",
                checked = settings.showMiniRadar,
                tag = "toggle_mini_radar"
            ) { checked ->
                onUpdateSettings { it.copy(showMiniRadar = checked) }
            }

            SettingSwitchRow(
                title = "شبكة المعايرة البصرية",
                subtitle = "إظهار خطوط المسح والشبكة التكتيكية",
                checked = settings.showGrid,
                tag = "toggle_grid"
            ) { checked ->
                onUpdateSettings { it.copy(showGrid = checked) }
            }

            SettingSwitchRow(
                title = "النطق الصوتي الذكي (TTS)",
                subtitle = "نطق أسماء العناصر المكتشفة وملخصات الذكاء الاصطناعي",
                checked = settings.voiceAnnouncements,
                tag = "toggle_voice_tts"
            ) { checked ->
                onUpdateSettings { it.copy(voiceAnnouncements = checked) }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = GlassCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(text = title, style = MaterialTheme.typography.bodyMedium, color = SkyIce)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = DeepVoid,
                    checkedTrackColor = NeonCyan
                ),
                modifier = Modifier.testTag(tag)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanHistorySheet(
    history: List<ScanLogEntry>,
    fps: Int,
    inferenceMs: Long,
    totalDetections: Int,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AbyssNavy,
        contentColor = SkyIce
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = NeonCyan)
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = SkyIce
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (history.isNotEmpty()) {
                        TextButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = LaserCoral, modifier = Modifier.size(18.dp))
                            Text("مسح", color = LaserCoral, modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_history_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق السجل", tint = MutedSlate)
                    }
                }
            }

            // Session Telemetry Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryCard("معدل الإطارات", "$fps FPS", NeonCyan, Modifier.weight(1f))
                TelemetryCard("زمن المعالجة", "$inferenceMs ms", CyberEmerald, Modifier.weight(1f))
                TelemetryCard("إجمالي الرصد", "$totalDetections", SkyIce, Modifier.weight(1f))
            }

            if (history.isEmpty()) {
                Surface(
                    color = GlassCard,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "لا توجد سجلات بعد. وجّه الكاميرا نحو الأشياء أو حلّل صورة من المعرض ليبدأ السجل التلقائي.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(history, key = { it.id }) { entry ->
                        Surface(
                            color = GlassCard,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (entry.isAiAnalyzed) CyberEmerald.copy(alpha = 0.45f) else GlassBorder,
                                    RoundedCornerShape(14.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (entry.thumbnail != null) {
                                    Image(
                                        bitmap = entry.thumbnail.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (entry.isAiAnalyzed) {
                                                Icon(
                                                    Icons.Default.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = CyberEmerald,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            Text(
                                                text = entry.topLabels.joinToString(" • ").ifBlank { "رصد مباشر" },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (entry.isAiAnalyzed) CyberEmerald else SkyIce
                                            )
                                        }
                                        Text(
                                            text = timeFormat.format(Date(entry.timestampMs)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSlate
                                        )
                                    }
                                    if (entry.summaryText.isNotBlank()) {
                                        Text(
                                            text = entry.summaryText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedSlate,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = GlassCard,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = value, style = MaterialTheme.typography.labelMedium, color = accent)
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
        }
    }
}
