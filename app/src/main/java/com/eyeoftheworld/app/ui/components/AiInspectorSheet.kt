package com.eyeoftheworld.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eyeoftheworld.app.AiInspectionState
import com.eyeoftheworld.app.R
import com.eyeoftheworld.app.ai.VisionChatMessage
import com.eyeoftheworld.app.ui.theme.AbyssNavy
import com.eyeoftheworld.app.ui.theme.CyberEmerald
import com.eyeoftheworld.app.ui.theme.DeepVoid
import com.eyeoftheworld.app.ui.theme.GlassBorder
import com.eyeoftheworld.app.ui.theme.GlassCard
import com.eyeoftheworld.app.ui.theme.LaserCoral
import com.eyeoftheworld.app.ui.theme.MutedSlate
import com.eyeoftheworld.app.ui.theme.NeonCyan
import com.eyeoftheworld.app.ui.theme.SkyIce
import com.eyeoftheworld.app.ui.theme.SolarAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiInspectorSheet(
    aiState: AiInspectionState,
    chatMessages: List<VisionChatMessage>,
    streamingReply: String?,
    isChatBusy: Boolean,
    chatError: String?,
    onAskFollowUp: (String) -> Unit,
    onRetryAnalysis: () -> Unit,
    onSpeakSummary: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (aiState is AiInspectionState.Idle) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var questionInput by remember { mutableStateOf("") }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(NeonCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "التحليل البصري الذكي",
                            style = MaterialTheme.typography.titleMedium,
                            color = SkyIce
                        )
                        Text(
                            text = "عين العالم • الذكاء الاصطناعي العميق",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_ai_inspector_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق التحليل",
                        tint = MutedSlate
                    )
                }
            }

            val snapshot = when (aiState) {
                is AiInspectionState.Loading -> aiState.snapshot
                is AiInspectionState.Success -> aiState.snapshot
                is AiInspectionState.Error -> aiState.snapshot
                AiInspectionState.Idle -> null
            }

            if (snapshot != null) {
                Image(
                    bitmap = snapshot.asImageBitmap(),
                    contentDescription = "اللقطة المحللة",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                )
            }

            when (aiState) {
                is AiInspectionState.Loading -> {
                    Surface(
                        color = GlassCard,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = NeonCyan,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = aiState.focusLabel?.let { "جارٍ تحليل: $it" }
                                    ?: "جارٍ فحص المشهد وحدود العناصر بالذكاء الاصطناعي...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SkyIce
                            )
                        }
                    }
                }

                is AiInspectionState.Error -> {
                    Surface(
                        color = LaserCoral.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, LaserCoral.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SkyIce
                            )
                            Button(
                                onClick = onRetryAnalysis,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonCyan,
                                    contentColor = DeepVoid
                                ),
                                modifier = Modifier.testTag("retry_ai_analysis_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("إعادة المحاولة")
                            }
                        }
                    }
                }

                is AiInspectionState.Success -> {
                    val res = aiState.result
                    Surface(
                        color = GlassCard,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = res.titleAr,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = CyberEmerald
                                    )
                                    Text(
                                        text = "${res.titleEn} • ${res.category}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MutedSlate
                                    )
                                }
                                IconButton(
                                    onClick = { onSpeakSummary("${res.titleAr}. ${res.detailedSummary}") },
                                    modifier = Modifier.testTag("speak_ai_summary_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "قراءة التحليل صوتياً",
                                        tint = NeonCyan
                                    )
                                }
                            }

                            Text(
                                text = res.detailedSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SkyIce
                            )

                            InfoSpecBlock(
                                icon = Icons.Default.Layers,
                                label = "الخامات والألوان",
                                value = res.materialAndColors,
                                accent = NeonCyan
                            )

                            InfoSpecBlock(
                                icon = Icons.Default.GraphicEq,
                                label = "الحدود والشكل الهندسي",
                                value = res.boundaryAndGeometry,
                                accent = CyberEmerald
                            )

                            if (res.practicalInsights.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.TipsAndUpdates,
                                            contentDescription = null,
                                            tint = SolarAmber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "ملاحظات ذكية",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = SolarAmber
                                        )
                                    }
                                    res.practicalInsights.forEach { insight ->
                                        Text(
                                            text = "• $insight",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SkyIce
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (res.suggestedQuestions.isNotEmpty()) {
                        Text(
                            text = "أسئلة سريعة مقترحة",
                            style = MaterialTheme.typography.titleMedium,
                            color = SkyIce
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(res.suggestedQuestions) { q ->
                                SuggestionChip(
                                    onClick = { if (!isChatBusy) onAskFollowUp(q) },
                                    label = {
                                        Text(
                                            text = q,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NeonCyan
                                        )
                                    },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = GlassCard
                                    ),
                                    border = SuggestionChipDefaults.suggestionChipBorder(
                                        enabled = true,
                                        borderColor = GlassBorder
                                    )
                                )
                            }
                        }
                    }

                    // Multi-turn Vision Chat messages
                    chatMessages.forEach { msg ->
                        ChatBubble(isUser = msg.isUser, text = msg.text)
                    }
                    if (streamingReply != null) {
                        ChatBubble(
                            isUser = false,
                            text = streamingReply.ifBlank { "جارٍ صياغة الإجابة..." }
                        )
                    }
                    if (chatError != null) {
                        Text(
                            text = chatError,
                            style = MaterialTheme.typography.bodySmall,
                            color = LaserCoral
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = questionInput,
                            onValueChange = { questionInput = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.ask_ai_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSlate
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = GlassBorder,
                                focusedTextColor = SkyIce,
                                unfocusedTextColor = SkyIce
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_followup_input")
                        )

                        IconButton(
                            onClick = {
                                val textToSend = questionInput
                                questionInput = ""
                                onAskFollowUp(textToSend)
                            },
                            enabled = !isChatBusy && questionInput.isNotBlank(),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (!isChatBusy && questionInput.isNotBlank()) NeonCyan else GlassCard
                                )
                                .testTag("send_ai_followup_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "إرسال السؤال",
                                tint = if (!isChatBusy && questionInput.isNotBlank()) DeepVoid else MutedSlate
                            )
                        }
                    }
                }

                AiInspectionState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun InfoSpecBlock(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DeepVoid.copy(alpha = 0.55f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = SkyIce
        )
    }
}

@Composable
private fun ChatBubble(isUser: Boolean, text: String) {
    val bg = if (isUser) NeonCyan.copy(alpha = 0.16f) else GlassCard
    val borderColor = if (isUser) NeonCyan.copy(alpha = 0.5f) else GlassBorder
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = bg,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .border(1.dp, borderColor, RoundedCornerShape(14.dp))
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = SkyIce,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}
