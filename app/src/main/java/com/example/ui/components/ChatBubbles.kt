package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.MusicPlaybackState
import com.example.audio.VoicePlaybackState
import com.example.data.local.ChatMessageEntity
import com.example.model.MessageType
import com.example.model.QuickReactionEmojis
import com.example.model.StickerCatalog
import com.example.ui.theme.AanyaGradients
import com.example.ui.theme.ElevatedPlum
import com.example.ui.theme.IgCoral
import com.example.ui.theme.IgMagenta
import com.example.ui.theme.IgViolet
import com.example.ui.theme.IncomingBubble
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.util.IndiaTime
import java.io.File

private val WaveformHeights = listOf(
    0.32f, 0.55f, 0.80f, 0.42f, 0.92f, 0.65f, 0.48f, 0.95f, 0.72f, 0.38f,
    0.62f, 0.88f, 0.50f, 0.76f, 1.0f, 0.68f, 0.44f, 0.84f, 0.58f, 0.36f,
    0.70f, 0.52f, 0.40f, 0.64f, 0.30f, 0.48f
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatMessageRow(
    message: ChatMessageEntity,
    showAvatar: Boolean,
    isGroupedTop: Boolean,
    isGroupedBottom: Boolean,
    isLastUserMessage: Boolean,
    voiceState: VoicePlaybackState,
    musicState: MusicPlaybackState,
    showReactionPicker: Boolean,
    onDoubleTapHeart: () -> Unit,
    onLongPress: () -> Unit,
    onSelectReaction: (String) -> Unit,
    onToggleVoicePlay: () -> Unit,
    onToggleMusicPreview: () -> Unit,
    onOpenFullSong: () -> Unit,
    onOpenSelfie: () -> Unit,
    onOpenReel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isUser = message.isFromUser
    val type = MessageType.entries.firstOrNull { it.name == message.messageType } ?: MessageType.TEXT
    val topOuter = 22.dp
    val bottomOuter = 22.dp
    val innerGrouped = 7.dp

    val bubbleShape = RoundedCornerShape(
        topStart = if (!isUser && isGroupedTop) innerGrouped else topOuter,
        topEnd = if (isUser && isGroupedTop) innerGrouped else topOuter,
        bottomStart = if (!isUser && isGroupedBottom) innerGrouped else bottomOuter,
        bottomEnd = if (isUser && isGroupedBottom) innerGrouped else bottomOuter
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        // Optional floating emoji reaction picker
        AnimatedVisibility(
            visible = showReactionPicker,
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = 0.82f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            )
        ) {
            ReactionPickerPill(
                currentReaction = message.reactionEmoji,
                onSelect = onSelectReaction,
                modifier = Modifier.padding(
                    start = if (isUser) 0.dp else 40.dp,
                    bottom = 6.dp
                )
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            if (!isUser) {
                Box(modifier = Modifier.width(34.dp), contentAlignment = Alignment.BottomCenter) {
                    if (showAvatar) {
                        LocalRasterImage(
                            resId = R.drawable.img_aanya_avatar,
                            contentDescription = stringResource(R.string.cd_aanya_avatar),
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            Box(contentAlignment = if (isUser) Alignment.BottomStart else Alignment.BottomEnd) {
                val interaction = remember { MutableInteractionSource() }
                val gestureMod = Modifier.combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {
                        when (type) {
                            MessageType.SELFIE, MessageType.PHOTO -> onOpenSelfie()
                            MessageType.REEL -> onOpenReel()
                            else -> Unit
                        }
                    },
                    onDoubleClick = onDoubleTapHeart,
                    onLongClick = onLongPress
                )

                when (type) {
                    MessageType.STICKER -> {
                        StickerBubbleContent(
                            stickerId = message.stickerId,
                            modifier = gestureMod
                        )
                    }

                    MessageType.SELFIE, MessageType.PHOTO -> {
                        SelfieBubbleCard(
                            message = message,
                            shape = bubbleShape,
                            modifier = gestureMod
                        )
                    }

                    MessageType.VOICE_NOTE -> {
                        val isActive = voiceState.activeMessageId == message.id && voiceState.isPlaying
                        val isLoading = voiceState.activeMessageId == message.id && voiceState.isLoading
                        val progress = if (voiceState.activeMessageId == message.id) voiceState.progress else 0f
                        val displaySec = if (voiceState.activeMessageId == message.id && voiceState.durationSec > 0) {
                            voiceState.durationSec
                        } else {
                            message.voiceDurationSec.coerceAtLeast(1)
                        }
                        VoiceNoteBubble(
                            message = message,
                            isUser = isUser,
                            shape = bubbleShape,
                            isPlaying = isActive,
                            isLoading = isLoading,
                            progress = progress,
                            durationSec = displaySec,
                            onTogglePlay = onToggleVoicePlay,
                            modifier = gestureMod
                        )
                    }

                    MessageType.MUSIC -> {
                        val key = "msg_${message.id}"
                        val isPlaying = musicState.activeKey == key && musicState.isPlaying
                        val isLoading = musicState.activeKey == key && musicState.isLoading
                        val progress = if (musicState.activeKey == key) musicState.progress else 0f
                        MusicShareCardBubble(
                            message = message,
                            isUser = isUser,
                            shape = bubbleShape,
                            isPlaying = isPlaying,
                            isLoading = isLoading,
                            progress = progress,
                            onTogglePlay = onToggleMusicPreview,
                            onOpenFullSong = onOpenFullSong,
                            modifier = gestureMod
                        )
                    }

                    MessageType.REEL -> {
                        ReelShareCardBubble(
                            message = message,
                            shape = bubbleShape,
                            onOpenReel = onOpenReel,
                            modifier = gestureMod
                        )
                    }

                    MessageType.TEXT -> {
                        TextBubble(
                            text = message.text,
                            isUser = isUser,
                            shape = bubbleShape,
                            modifier = gestureMod
                        )
                    }
                }

                // Floating Instagram reaction badge on bottom corner
                if (!message.reactionEmoji.isNullOrEmpty()) {
                    Box(
                        modifier = Modifier
                            .offset(
                                x = if (isUser) (-6).dp else 6.dp,
                                y = 10.dp
                            )
                            .clip(CircleShape)
                            .background(ElevatedPlum)
                            .border(1.5.dp, ObsidianBg, CircleShape)
                            .clickable(onClick = onLongPress)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(text = message.reactionEmoji, fontSize = 13.sp)
                    }
                }
            }
        }

        // Subtle spacing / timestamp / Seen receipt
        val hasReaction = !message.reactionEmoji.isNullOrEmpty()
        if (isLastUserMessage) {
            Text(
                text = stringResource(R.string.seen_label),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                modifier = Modifier.padding(top = if (hasReaction) 12.dp else 3.dp, end = 6.dp)
            )
        } else if (!isGroupedBottom) {
            Text(
                text = formatDmTime(message.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                modifier = Modifier.padding(
                    top = if (hasReaction) 12.dp else 4.dp,
                    start = if (isUser) 0.dp else 44.dp,
                    end = if (isUser) 6.dp else 0.dp
                )
            )
        } else if (hasReaction) {
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ReelShareCardBubble(
    message: ChatMessageEntity,
    shape: RoundedCornerShape,
    onOpenReel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val creatorHandle = message.reelCreator?.takeIf { it.isNotBlank() }?.let {
        if (it.startsWith("@")) it else "@$it"
    } ?: "@instagram.reel"
    val caption = message.reelTitle?.takeIf { it.isNotBlank() }
        ?: message.text.takeIf { it.isNotBlank() }
        ?: "Instagram Reel"

    Column(
        modifier = modifier
            .width(226.dp)
            .clip(shape)
            .background(Color(0xFF1A1A1A))
            .border(0.8.dp, SubtleOutline, shape)
            .testTag("reel_card_${message.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 14f)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF281A38), Color(0xFF161616), Color(0xFF0A0A0A))
                    )
                )
        ) {
            if (!message.reelThumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = message.reelThumbnailUrl,
                    contentDescription = caption,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Black.copy(alpha = 0.15f),
                                    Color.Black.copy(alpha = 0.80f)
                                )
                            )
                        )
                )
            }

            // Top IG Reel creator bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(AanyaGradients.reelsBadge),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = creatorHandle,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "Reel",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // Center Play button
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .minimumInteractiveComponentSize()
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    .clickable(onClick = onOpenReel)
                    .testTag("reel_play_${message.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Watch Reel",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }

            // Bottom reel title & Watch CTA
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = Color(0xFF8CC5FF),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Tap to watch Reel",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF8CC5FF),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (message.text.isNotBlank() && message.text != caption) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun TextBubble(
    text: String,
    isUser: Boolean,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    val bgModifier = if (isUser) {
        Modifier
            .clip(shape)
            .background(AanyaGradients.outgoingBubble)
    } else {
        Modifier
            .clip(shape)
            .background(IncomingBubble)
    }

    Box(
        modifier = modifier
            .widthIn(max = 278.dp)
            .then(bgModifier)
            .padding(horizontal = 15.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary
        )
    }
}

@Composable
private fun MusicShareCardBubble(
    message: ChatMessageEntity,
    isUser: Boolean,
    shape: RoundedCornerShape,
    isPlaying: Boolean,
    isLoading: Boolean,
    progress: Float,
    onTogglePlay: () -> Unit,
    onOpenFullSong: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgBrush = if (isUser) {
        Brush.linearGradient(colors = listOf(Color(0xFF421C66), Color(0xFF6B1E56)))
    } else {
        Brush.linearGradient(colors = listOf(Color(0xFF211833), Color(0xFF1A1527)))
    }
    Column(
        modifier = modifier
            .widthIn(min = 246.dp, max = 278.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, if (isPlaying) IgCoral else IgMagenta.copy(alpha = 0.45f), shape)
            .padding(12.dp)
            .testTag("music_card_${message.id}"),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(IgViolet, IgMagenta, IgCoral))),
                contentAlignment = Alignment.Center
            ) {
                if (!message.musicArtworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = message.musicArtworkUrl,
                        contentDescription = message.musicTitle ?: "Album cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message.musicTitle ?: "Trending Track",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = message.musicArtist ?: "Global Artist",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!message.musicLanguage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "🎵 ${message.musicLanguage}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        if (message.text.isNotBlank()) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.92f)
            )
        }

        if (isPlaying || progress > 0f) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = IgCoral,
                trackColor = Color.White.copy(alpha = 0.18f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(AanyaGradients.sendButton)
                    .clickable(onClick = onTogglePlay)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("music_play_${message.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Text(
                    text = when {
                        isLoading -> "Loading…"
                        isPlaying -> "Playing"
                        else -> "Preview"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onOpenFullSong)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("music_open_${message.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = "Open full song",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Full Song",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun VoiceNoteBubble(
    message: ChatMessageEntity,
    isUser: Boolean,
    shape: RoundedCornerShape,
    isPlaying: Boolean,
    isLoading: Boolean,
    progress: Float,
    durationSec: Int,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cdText = stringResource(
        if (isPlaying) R.string.cd_pause_voice else R.string.cd_play_voice
    )
    val bgBrush = if (isUser) {
        Brush.linearGradient(colors = listOf(Color(0xFF5B21B6), Color(0xFFBE185D)))
    } else {
        Brush.linearGradient(colors = listOf(Color(0xFF281C3E), Color(0xFF211A30)))
    }
    Column(
        modifier = modifier
            .widthIn(min = 236.dp, max = 278.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, if (isUser) Color.White.copy(alpha = 0.25f) else IgViolet.copy(alpha = 0.45f), shape)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onTogglePlay)
                    .semantics { contentDescription = cdText }
                    .testTag("voice_play_${message.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(AanyaGradients.sendButton),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.5.dp)
            ) {
                WaveformHeights.forEachIndexed { index, ratio ->
                    val threshold = index.toFloat() / WaveformHeights.size.toFloat()
                    val lit = isPlaying && threshold <= progress
                    val pulse = if (isPlaying) {
                        val wave = ((index + (progress * 18).toInt()) % 3) * 0.08f
                        (ratio + wave).coerceAtMost(1f)
                    } else {
                        ratio
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((26f * pulse).dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (lit) Brush.verticalGradient(listOf(IgCoral, IgMagenta))
                                else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.30f)))
                            )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = IgCoral,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = when {
                        isLoading -> "Generating natural voice…"
                        isUser -> "Your voice note"
                        else -> stringResource(R.string.voice_note_natural_tag)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) Color.White.copy(alpha = 0.85f) else TextSecondary
                )
            }
            val remainingSec = if (isPlaying) {
                ((1f - progress) * durationSec).toInt().coerceAtLeast(0)
            } else {
                durationSec
            }
            Text(
                text = "0:${remainingSec.toString().padStart(2, '0')}",
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun StickerBubbleContent(
    stickerId: String?,
    modifier: Modifier = Modifier
) {
    val spec = StickerCatalog.findById(stickerId)
    Column(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (spec.usesArtwork) {
            LocalRasterImage(
                resId = R.drawable.img_sticker_hug,
                contentDescription = spec.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(132.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            StickerCaptionPill(text = spec.hinglishCaption, start = spec.gradientStart, end = spec.gradientEnd)
        } else {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(listOf(spec.gradientStart, spec.gradientEnd))
                    )
                    .border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = spec.emoji, fontSize = 44.sp)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = spec.hinglishCaption,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StickerCaptionPill(text: String, start: Color, end: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(start, end)))
            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SelfieBubbleCard(
    message: ChatMessageEntity,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    val localPath = message.imagePath
    Box(
        modifier = modifier
            .width(232.dp)
            .aspectRatio(3f / 4f)
            .clip(shape)
            .border(1.dp, SubtleOutline, shape)
            .testTag("selfie_card_${message.id}")
    ) {
        if (!localPath.isNullOrBlank()) {
            AsyncImage(
                model = File(localPath),
                contentDescription = message.text.ifBlank { "Shared gallery photo" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val resId = resolveSelfieDrawable(message.selfieResName)
            LocalRasterImage(
                resId = resId,
                contentDescription = message.text.ifBlank { "Aanya selfie" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (message.text.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun ReactionPickerPill(
    currentReaction: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = ElevatedPlum,
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        modifier = modifier.border(1.dp, SubtleOutline, CircleShape)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickReactionEmojis.forEach { emoji ->
                val isSelected = currentReaction == emoji
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) IgViolet.copy(alpha = 0.35f) else Color.Transparent)
                        .clickable { onSelect(emoji) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = emoji, fontSize = 20.sp)
                }
            }
        }
    }
}

@Composable
fun TypingIndicatorRow(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "typing")
    val dot1 by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(450, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 150, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d3"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        LocalRasterImage(
            resId = R.drawable.img_aanya_avatar,
            contentDescription = stringResource(R.string.cd_aanya_avatar),
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(IncomingBubble)
                .border(0.7.dp, SubtleOutline, RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(dot1 to IgViolet, dot2 to IgMagenta, dot3 to IgCoral).forEach { (scale, color) ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .scale(scale)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}

@Composable
fun IstDateDividerChip(label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = ElevatedPlum.copy(alpha = 0.85f),
            shape = CircleShape,
            modifier = Modifier.border(0.7.dp, SubtleOutline, CircleShape)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

private fun formatDmTime(timestamp: Long): String = IndiaTime.formatClockIst(timestamp)
