package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.CompanionSettingsEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MoodLogEntity
import com.example.model.AanyaOwnMood
import com.example.model.MemoryCategory
import com.example.model.MoodType
import com.example.ui.theme.ElevatedPlum
import com.example.ui.theme.IgCoral
import com.example.ui.theme.IgMagenta
import com.example.ui.theme.IgViolet
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VelvetSurface
import com.example.util.IndiaTime

@Composable
fun MemoriesScreen(
    currentMood: MoodType,
    settings: CompanionSettingsEntity,
    memories: List<MemoryEntity>,
    moodLogs: List<MoodLogEntity>,
    isAddDialogOpen: Boolean,
    onCheckInMood: (MoodType) -> Unit,
    onOpenAddDialog: () -> Unit,
    onCloseAddDialog: () -> Unit,
    onAddMemory: (String, String, MemoryCategory) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "header") {
                Column {
                    Text(
                        text = stringResource(R.string.memories_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.memories_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            item(key = "aanya_own_mind") {
                AanyaOwnMindCard(settings = settings)
            }

            item(key = "mood_pulse") {
                MoodPulseHeroCard(
                    currentMood = currentMood,
                    onCheckInMood = onCheckInMood
                )
            }

            if (moodLogs.isNotEmpty()) {
                item(key = "mood_journey") {
                    MoodJourneyCard(moodLogs = moodLogs)
                }
            }

            item(key = "memories_section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saved Memories (${memories.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Auto-Saved • Safe",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF34D399)
                    )
                }
            }

            if (memories.isEmpty()) {
                item(key = "empty_memories") {
                    EmptyMemoriesCard()
                }
            } else {
                items(items = memories, key = { it.id }) { memory ->
                    MemoryCard(
                        memory = memory,
                        onDelete = { onDeleteMemory(memory.id) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenAddDialog,
            containerColor = IgMagenta,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_memory_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_add_memory)
            )
        }
    }

    if (isAddDialogOpen) {
        AddMemoryDialog(
            onDismiss = onCloseAddDialog,
            onSave = onAddMemory
        )
    }
}

@Composable
private fun AanyaOwnMindCard(settings: CompanionSettingsEntity) {
    val mood = AanyaOwnMood.safeValueOf(settings.aanyaOwnMood)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(mood.accent.copy(alpha = 0.24f), VelvetSurface)
                )
            )
            .border(1.dp, mood.accent.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = mood.emoji, fontSize = 30.sp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.aanya_mind_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = "Feeling ${mood.label}",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }
        }
        Text(
            text = "\"${settings.aanyaInnerThought}\"",
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Energy", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text("${settings.aanyaEnergy}%", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
                LinearProgressIndicator(
                    progress = { settings.aanyaEnergy / 100f },
                    color = IgCoral,
                    trackColor = ObsidianBg,
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Closeness", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text("${settings.aanyaCloseness}%", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
                LinearProgressIndicator(
                    progress = { settings.aanyaCloseness / 100f },
                    color = IgMagenta,
                    trackColor = ObsidianBg,
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                )
            }
        }
    }
}

@Composable
private fun MoodPulseHeroCard(
    currentMood: MoodType,
    onCheckInMood: (MoodType) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        currentMood.accent.copy(alpha = 0.25f),
                        Color(0xFF1F1633)
                    )
                )
            )
            .border(1.dp, currentMood.accent.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(currentMood.accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = currentMood.emoji, fontSize = 28.sp)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.mood_pulse_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = currentMood.hinglishLabel,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "\"${currentMood.empathyLine}\"",
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary.copy(alpha = 0.92f)
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.mood_checkin_title),
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MoodType.entries.forEach { mood ->
                val selected = mood == currentMood
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { onCheckInMood(mood) }
                        .testTag("mood_checkin_${mood.name}"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (selected) mood.accent.copy(alpha = 0.28f) else ElevatedPlum,
                        modifier = Modifier.border(
                            1.dp,
                            if (selected) mood.accent else SubtleOutline,
                            CircleShape
                        )
                    ) {
                        Text(
                            text = "${mood.emoji} ${mood.displayLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else TextSecondary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodJourneyCard(moodLogs: List<MoodLogEntity>) {
    val recent = remember(moodLogs) { moodLogs.take(7).reversed() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(VelvetSurface)
            .border(1.dp, SubtleOutline, RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Psychology,
                contentDescription = null,
                tint = IgViolet,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.mood_journey_title),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            recent.forEach { log ->
                val mood = MoodType.safeValueOf(log.mood)
                val barHeight = when (mood) {
                    MoodType.HAPPY -> 64.dp
                    MoodType.ROMANTIC -> 58.dp
                    MoodType.BORED -> 40.dp
                    MoodType.SLEEPY -> 34.dp
                    MoodType.STRESSED -> 26.dp
                    MoodType.SAD -> 22.dp
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = mood.emoji, fontSize = 18.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(barHeight)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(mood.accent, mood.accent.copy(alpha = 0.25f))
                                )
                            )
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = IndiaTime.formatDayMonthIst(log.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoryCard(
    memory: MemoryEntity,
    onDelete: () -> Unit
) {
    val category = MemoryCategory.safeValueOf(memory.category)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(VelvetSurface)
            .border(1.dp, SubtleOutline, RoundedCornerShape(20.dp))
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ElevatedPlum),
            contentAlignment = Alignment.Center
        ) {
            Text(text = category.emoji, fontSize = 20.sp)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = memory.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Surface(
                    color = IgViolet.copy(alpha = 0.22f),
                    shape = CircleShape
                ) {
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD9C2FF),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = memory.detail,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("delete_memory_${memory.id}")
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.cd_delete_memory),
                tint = TextTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun EmptyMemoriesCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(VelvetSurface)
            .border(1.dp, SubtleOutline, RoundedCornerShape(22.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = null,
            tint = IgMagenta,
            modifier = Modifier.size(34.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.memories_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.memories_empty_body),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun AddMemoryDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, MemoryCategory) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MemoryCategory.LIKES) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedPlum,
        title = {
            Text(
                text = stringResource(R.string.add_memory_title),
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.memory_title_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_title_input")
                )
                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it },
                    label = { Text(stringResource(R.string.memory_detail_hint)) },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_detail_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MemoryCategory.entries.forEach { cat ->
                        val active = cat == category
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { category = cat },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (active) IgMagenta.copy(alpha = 0.28f) else VelvetSurface,
                                modifier = Modifier.border(
                                    1.dp,
                                    if (active) IgMagenta else SubtleOutline,
                                    CircleShape
                                )
                            ) {
                                Text(
                                    text = "${cat.emoji} ${cat.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) Color.White else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, detail, category) },
                enabled = title.isNotBlank() && detail.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = IgMagenta),
                modifier = Modifier.testTag("save_memory_button")
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel), color = TextSecondary)
            }
        }
    )
}
