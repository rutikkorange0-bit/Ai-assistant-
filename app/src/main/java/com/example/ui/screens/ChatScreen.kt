package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.MusicPlaybackState
import com.example.audio.VoicePlaybackState
import com.example.audio.VoiceRecordingState
import com.example.data.local.ChatMessageEntity
import com.example.model.AanyaOwnMood
import com.example.ui.components.AanyaInnerThoughtBanner
import com.example.ui.components.ChatComposerBar
import com.example.ui.components.ChatMessageRow
import com.example.ui.components.ChatTopHeader
import com.example.ui.components.IstDateDividerChip
import com.example.ui.components.QuickPromptStrip
import com.example.ui.components.StickerTray
import com.example.ui.components.TypingIndicatorRow
import com.example.ui.theme.IgMagenta
import com.example.ui.theme.IgViolet
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleOutline
import com.example.util.IndiaTime

@Composable
fun ChatScreen(
    messages: List<ChatMessageEntity>,
    externalDraft: String,
    aanyaOwnMood: AanyaOwnMood,
    aanyaInnerThought: String,
    isTyping: Boolean,
    isStickerTrayOpen: Boolean,
    activeReactionMessageId: Long?,
    voiceState: VoicePlaybackState,
    recordingState: VoiceRecordingState,
    musicState: MusicPlaybackState,
    onExternalDraftConsumed: () -> Unit,
    onSendText: (String) -> Unit,
    onQuickPrompt: (String) -> Unit,
    onRequestSelfie: () -> Unit,
    onPickGalleryPhoto: () -> Unit,
    onRequestVoice: () -> Unit,
    onRequestMusic: () -> Unit,
    onOpenMusicSheet: () -> Unit,
    onOpenReelSheet: () -> Unit,
    onRequestReel: () -> Unit,
    onStartRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onSendVoiceRecording: () -> Unit,
    onToggleStickerTray: () -> Unit,
    onCloseStickerTray: () -> Unit,
    onSendSticker: (String) -> Unit,
    onToggleVoicePlay: (ChatMessageEntity) -> Unit,
    onToggleMusicPreview: (ChatMessageEntity) -> Unit,
    onOpenFullSong: (ChatMessageEntity) -> Unit,
    onOpenSelfie: (ChatMessageEntity) -> Unit,
    onOpenReel: (ChatMessageEntity) -> Unit,
    onDoubleTapHeart: (ChatMessageEntity) -> Unit,
    onLongPressMessage: (Long) -> Unit,
    onSelectReaction: (ChatMessageEntity, String) -> Unit,
    onDismissReaction: () -> Unit,
    errorMessage: String? = null,
    onDismissError: () -> Unit = {},
    onRetryLastMessage: () -> Unit = {},
    onMoodPillClick: () -> Unit,
    onResetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val lastUserIndex = remember(messages) { messages.indexOfLast { it.isFromUser } }

    LaunchedEffect(messages.size, isTyping) {
        val target = messages.size + (if (isTyping) 1 else 0) - 1
        if (target >= 0) {
            listState.animateScrollToItem(target)
        }
    }

    BackHandler(enabled = isStickerTrayOpen || activeReactionMessageId != null) {
        when {
            activeReactionMessageId != null -> onDismissReaction()
            isStickerTrayOpen -> onCloseStickerTray()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        ChatTopHeader(
            aanyaMood = aanyaOwnMood,
            isTyping = isTyping,
            onMoodClick = onMoodPillClick,
            onResetClick = onResetClick
        )
        HorizontalDivider(thickness = 0.6.dp, color = SubtleOutline)

        AanyaInnerThoughtBanner(
            thought = aanyaInnerThought,
            aanyaMood = aanyaOwnMood,
            onClick = onMoodPillClick
        )

        // Messages feed
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (activeReactionMessageId != null) onDismissReaction()
                }
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("chat_message_list")
            ) {
                itemsIndexed(
                    items = messages,
                    key = { _, msg -> msg.id },
                    contentType = { _, msg -> msg.messageType }
                ) { index, msg ->
                    val prev = messages.getOrNull(index - 1)
                    val next = messages.getOrNull(index + 1)
                    val showDateChip = prev == null || !IndiaTime.isSameIstDay(prev.timestamp, msg.timestamp)
                    val isGroupedTop = !showDateChip && prev.isFromUser == msg.isFromUser &&
                        (msg.timestamp - prev.timestamp) < 120_000L
                    val isGroupedBottom = next != null && next.isFromUser == msg.isFromUser &&
                        IndiaTime.isSameIstDay(next.timestamp, msg.timestamp) &&
                        (next.timestamp - msg.timestamp) < 120_000L
                    val showAvatar = !msg.isFromUser && !isGroupedBottom

                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (showDateChip) {
                            IstDateDividerChip(label = IndiaTime.formatDateSeparatorIst(msg.timestamp))
                        }

                        ChatMessageRow(
                            message = msg,
                            showAvatar = showAvatar,
                            isGroupedTop = isGroupedTop,
                            isGroupedBottom = isGroupedBottom,
                            isLastUserMessage = index == lastUserIndex && !isTyping && index < messages.lastIndex,
                            voiceState = voiceState,
                            musicState = musicState,
                            showReactionPicker = activeReactionMessageId == msg.id,
                            onDoubleTapHeart = { onDoubleTapHeart(msg) },
                            onLongPress = { onLongPressMessage(msg.id) },
                            onSelectReaction = { emoji -> onSelectReaction(msg, emoji) },
                            onToggleVoicePlay = { onToggleVoicePlay(msg) },
                            onToggleMusicPreview = { onToggleMusicPreview(msg) },
                            onOpenFullSong = { onOpenFullSong(msg) },
                            onOpenSelfie = { onOpenSelfie(msg) },
                            onOpenReel = { onOpenReel(msg) },
                            modifier = Modifier.padding(
                                top = if (isGroupedTop) 0.dp else 6.dp
                            )
                        )
                    }
                }

                if (isTyping) {
                    item(key = "typing_indicator") {
                        TypingIndicatorRow(modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            val canRetry = !isTyping && messages.lastOrNull()?.isFromUser == true
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF3B1522))
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                    .testTag("chat_error_banner"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFFCBD6),
                    modifier = Modifier.weight(1f)
                )
                if (canRetry) {
                    TextButton(
                        onClick = onRetryLastMessage,
                        modifier = Modifier.testTag("chat_error_retry_button")
                    ) {
                        Text(
                            text = "Retry",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                TextButton(onClick = onDismissError) {
                    Text(text = "OK", color = Color(0xFFFFCBD6))
                }
            }
        }

        // Quick prompt suggestion chips
        QuickPromptStrip(
            onPromptClick = onQuickPrompt,
            onRequestSelfie = onRequestSelfie,
            onPickGalleryPhoto = onPickGalleryPhoto,
            onOpenReelSheet = onOpenReelSheet,
            onRequestReel = onRequestReel,
            onRequestVoice = onRequestVoice,
            onRequestMusic = onRequestMusic,
            onOpenMusicSheet = onOpenMusicSheet
        )

        // Authentic Instagram DM pill composer (isolated typing state for 120fps smooth input)
        ChatComposerBar(
            externalDraft = externalDraft,
            isStickerOpen = isStickerTrayOpen,
            isBusy = isTyping,
            recordingState = recordingState,
            onExternalDraftConsumed = onExternalDraftConsumed,
            onToggleStickers = onToggleStickerTray,
            onPickGalleryPhoto = onPickGalleryPhoto,
            onOpenReelSheet = onOpenReelSheet,
            onOpenMusicSheet = onOpenMusicSheet,
            onRequestSelfie = onRequestSelfie,
            onStartRecording = onStartRecording,
            onCancelRecording = onCancelRecording,
            onSendVoiceRecording = onSendVoiceRecording,
            onSendText = onSendText
        )

        // Slide-up Instagram sticker tray
        AnimatedVisibility(
            visible = isStickerTrayOpen,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            StickerTray(
                onSelectSticker = onSendSticker,
                onClose = onCloseStickerTray
            )
        }
    }
}
