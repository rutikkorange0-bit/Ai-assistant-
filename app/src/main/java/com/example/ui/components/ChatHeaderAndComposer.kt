package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.VoiceRecordingState
import com.example.model.AanyaOwnMood
import com.example.ui.theme.AanyaGradients
import com.example.ui.theme.ElevatedPlum
import com.example.ui.theme.GlassChrome
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgMagenta
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.PreviewBannerBg
import com.example.ui.theme.PreviewBannerText
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.util.IndiaTime
import kotlinx.coroutines.delay

@Composable
fun ChatTopHeader(
    aanyaMood: AanyaOwnMood,
    isTyping: Boolean,
    onMoodClick: () -> Unit,
    onResetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val istClock = remember(nowMs) { IndiaTime.formatClockWithTagIst(nowMs) }

    // Authentic Instagram DM Top Bar
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(GlassChrome)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Story-gradient avatar ring + green online indicator
        Box(modifier = Modifier.size(46.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(AanyaGradients.storyRing)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(ObsidianBg)
                    .padding(2.dp)
            ) {
                LocalRasterImage(
                    resId = R.drawable.img_aanya_avatar,
                    contentDescription = stringResource(R.string.cd_aanya_avatar),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(ObsidianBg)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(OnlineGreen)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.companion_name),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val statusLabel = stringResource(
                if (isTyping) R.string.companion_status_typing
                else R.string.companion_status_online
            )
            Text(
                text = "$statusLabel • $istClock",
                style = MaterialTheme.typography.bodySmall,
                color = if (isTyping) IgBlue else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Living mood pill
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(onClick = onMoodClick)
                .testTag("header_mood_pill"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = ElevatedPlum,
                modifier = Modifier.border(0.8.dp, aanyaMood.accent.copy(alpha = 0.55f), CircleShape)
            ) {
                Text(
                    text = "${aanyaMood.emoji} ${aanyaMood.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = aanyaMood.accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        IconButton(
            onClick = onResetClick,
            modifier = Modifier.testTag("history_backup_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = "Chat history & backup",
                tint = TextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun AanyaInnerThoughtBanner(
    thought: String,
    aanyaMood: AanyaOwnMood,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Styled like an Instagram DM active Note strip
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(PreviewBannerBg)
            .border(0.6.dp, SubtleOutline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("aanya_thought_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = aanyaMood.accent,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = "Note: \"$thought\"",
            style = MaterialTheme.typography.labelSmall,
            color = PreviewBannerText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun QuickPromptStrip(
    onPromptClick: (String) -> Unit,
    onRequestSelfie: () -> Unit,
    onPickGalleryPhoto: () -> Unit,
    onOpenReelSheet: () -> Unit,
    onRequestReel: () -> Unit,
    onRequestVoice: () -> Unit,
    onRequestMusic: () -> Unit,
    onOpenMusicSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PromptChip(text = "🎬 Aanya ki Reel", testTag = "chip_aanya_reel", onClick = onRequestReel)
        PromptChip(text = "🔗 Reel bhejo", testTag = "chip_reel", onClick = onOpenReelSheet)
        PromptChip(text = "🖼️ Gallery", testTag = "chip_gallery", onClick = onPickGalleryPhoto)
        PromptChip(text = "🎵 Music", testTag = "chip_share_music", onClick = onOpenMusicSheet)
        PromptChip(text = "📸 Selfie", testTag = "chip_selfie", onClick = onRequestSelfie)
        PromptChip(text = "🎙️ Voice", testTag = "chip_voice", onClick = onRequestVoice)
        PromptChip(text = "🎧 Gaana sunao", testTag = "chip_music", onClick = onRequestMusic)
        PromptChip(text = "🥺 Mood off hai", testTag = "chip_mood_off") {
            onPromptClick("Aaj mood thoda off hai yaar")
        }
        PromptChip(text = "☕ Chai piyoge?", testTag = "chip_bored") {
            onPromptClick("Bore ho raha hoon, chai piyoge?")
        }
    }
}

@Composable
private fun PromptChip(
    text: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF1A1A1A),
            modifier = Modifier.border(0.7.dp, SubtleOutline, CircleShape)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun ChatComposerBar(
    externalDraft: String,
    isStickerOpen: Boolean,
    isBusy: Boolean,
    recordingState: VoiceRecordingState,
    onExternalDraftConsumed: () -> Unit,
    onToggleStickers: () -> Unit,
    onPickGalleryPhoto: () -> Unit,
    onOpenReelSheet: () -> Unit,
    onOpenMusicSheet: () -> Unit,
    onRequestSelfie: () -> Unit,
    onStartRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onSendVoiceRecording: () -> Unit,
    onSendText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Keep typing buffer local to the composer so keystrokes NEVER recompose the message list or screen
    var localDraft by remember { androidx.compose.runtime.mutableStateOf("") }
    LaunchedEffect(externalDraft) {
        if (externalDraft.isNotEmpty()) {
            localDraft = externalDraft
            onExternalDraftConsumed()
        }
    }

    val sendCurrent = {
        val trimmed = localDraft.trim()
        if (trimmed.isNotEmpty() && !isBusy) {
            localDraft = ""
            onSendText(trimmed)
        }
    }

    if (recordingState.isRecording) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .background(ObsidianBg)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(ElevatedPlum)
                    .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.7f), RoundedCornerShape(26.dp))
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCancelRecording,
                    modifier = Modifier.testTag("cancel_recording_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Cancel voice note",
                        tint = Color(0xFFF87171),
                        modifier = Modifier.size(21.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size((10f + (recordingState.amplitude * 6f)).dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Recording… 0:${recordingState.elapsedSec.toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(IgBlue)
                    .clickable(onClick = onSendVoiceRecording)
                    .testTag("send_voice_note_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send voice note",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        return
    }

    // Authentic Instagram DM pill composer:
    // Left IG Blue circular Camera/Gallery icon | Message... input | Reel, Music, Sticker | Mic or Send
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(ElevatedPlum)
                .padding(start = 2.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Iconic Instagram Blue circular Gallery / Photo button
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isBusy, onClick = onPickGalleryPhoto)
                    .testTag("composer_gallery_button"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(IgBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = "Send photo from gallery",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (localDraft.isEmpty()) {
                    Text(
                        text = "Message…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }
                BasicTextField(
                    value = localDraft,
                    onValueChange = { localDraft = it },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                    cursorBrush = SolidColor(IgBlue),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendCurrent() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_message_input")
                )
            }

            if (localDraft.isBlank()) {
                IconButton(
                    onClick = onOpenReelSheet,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("composer_reel_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = "Send Instagram Reel",
                        tint = TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onOpenMusicSheet,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("composer_music_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = "Send global music",
                        tint = TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onToggleStickers,
                    modifier = Modifier.testTag("sticker_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mood,
                        contentDescription = stringResource(R.string.cd_open_stickers),
                        tint = if (isStickerOpen) IgMagenta else TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        // Far-right Instagram action circle: Send (blue) when typing, Mic voice note when empty
        val hasDraft = localDraft.isNotBlank()
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isBusy -> ElevatedPlum
                        hasDraft -> IgBlue
                        else -> ElevatedPlum
                    }
                )
                .clickable(
                    enabled = !isBusy,
                    onClick = { if (hasDraft) sendCurrent() else onStartRecording() }
                )
                .testTag(if (hasDraft) "send_message_button" else "record_voice_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (hasDraft) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Mic,
                contentDescription = if (hasDraft) stringResource(R.string.cd_send_message) else "Record voice note",
                tint = if (!isBusy) Color.White else TextTertiary,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
