package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.MusicPlaybackState
import com.example.audio.VoicePlaybackState
import com.example.data.local.ChatMessageEntity
import com.example.data.local.CompanionSettingsEntity
import com.example.model.CompanionVibe
import com.example.model.VoicePersona
import com.example.ui.components.LocalRasterImage
import com.example.ui.components.resolveSelfieDrawable
import com.example.ui.theme.AanyaGradients
import com.example.ui.theme.ElevatedPlum
import com.example.ui.theme.IgCoral
import com.example.ui.theme.IgMagenta
import com.example.ui.theme.IgViolet
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PreviewBannerBg
import com.example.ui.theme.PreviewBannerBorder
import com.example.ui.theme.PreviewBannerText
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VelvetSurface
import java.io.File

@Composable
fun MomentsScreen(
    messages: List<ChatMessageEntity>,
    settings: CompanionSettingsEntity,
    voiceState: VoicePlaybackState,
    musicState: MusicPlaybackState,
    onOpenSelfie: (ChatMessageEntity) -> Unit,
    onOpenReel: (ChatMessageEntity) -> Unit = {},
    onToggleVoicePlay: (ChatMessageEntity) -> Unit,
    onToggleMusicPreview: (ChatMessageEntity) -> Unit,
    onOpenFullSong: (ChatMessageEntity) -> Unit,
    onSelectVibe: (CompanionVibe) -> Unit,
    onSelectVoicePersona: (String) -> Unit,
    onRateChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selfies = remember(messages) {
        val sharedPhotos = messages.filter {
            (it.messageType == "SELFIE") || (it.messageType == "PHOTO" && !it.imagePath.isNullOrBlank())
        }.reversed()
        val galleryDefaults = listOf(
            ChatMessageEntity(
                id = -1,
                text = "Golden hour balcony chai moment",
                isFromUser = false,
                messageType = "SELFIE",
                selfieResName = "img_aanya_chai"
            ),
            ChatMessageEntity(
                id = -2,
                text = "Baarish aur warm fairy lights",
                isFromUser = false,
                messageType = "SELFIE",
                selfieResName = "img_aanya_evening"
            ),
            ChatMessageEntity(
                id = -3,
                text = "Cozy lavender evening smile",
                isFromUser = false,
                messageType = "SELFIE",
                selfieResName = "img_aanya_avatar"
            )
        )
        (sharedPhotos + galleryDefaults).distinctBy { it.imagePath ?: it.selfieResName }
    }

    val voiceNotes = remember(messages) {
        messages.filter { it.messageType == "VOICE_NOTE" }.reversed()
    }

    val sharedMusic = remember(messages) {
        messages.filter { it.messageType == "MUSIC" }.reversed()
    }

    val sharedReels = remember(messages) {
        messages.filter { it.messageType == "REEL" }.reversed()
    }

    val currentVibe = CompanionVibe.safeValueOf(settings.vibe)

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        item(key = "header") {
            Column {
                Text(
                    text = stringResource(R.string.moments_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(R.string.moments_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Instagram Profile-style 3-column Square Photo Grid
        item(key = "gallery_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${stringResource(R.string.gallery_section_title)} (${selfies.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    selfies.chunked(3).forEach { rowPhotos ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            rowPhotos.forEach { photo ->
                                val localPath = photo.imagePath
                                val label = photo.text.ifBlank {
                                    if (photo.isFromUser) "Tumhari photo" else "Aanya selfie"
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(ElevatedPlum)
                                        .clickable { onOpenSelfie(photo) }
                                        .testTag("gallery_photo_${photo.id}")
                                ) {
                                    if (!localPath.isNullOrBlank()) {
                                        AsyncImage(
                                            model = File(localPath),
                                            contentDescription = label,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        LocalRasterImage(
                                            resId = resolveSelfieDrawable(photo.selfieResName),
                                            contentDescription = label,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowPhotos.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Saved Shared Instagram Reels
        if (sharedReels.isNotEmpty()) {
            item(key = "shared_reels_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = IgMagenta,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Shared Reels (${sharedReels.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    sharedReels.forEach { reel ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ElevatedPlum)
                                .border(0.8.dp, SubtleOutline, RoundedCornerShape(14.dp))
                                .clickable { onOpenReel(reel) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AanyaGradients.reelsBadge),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!reel.reelThumbnailUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = reel.reelThumbnailUrl,
                                        contentDescription = reel.reelTitle ?: "Reel",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reel.reelTitle?.ifBlank { "Instagram Reel" } ?: "Instagram Reel",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "@${reel.reelCreator?.removePrefix("@").orEmpty().ifBlank { "instagram.reel" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open Reel",
                                tint = IgCoral,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Companion Vibe selector
        item(key = "vibe_selector") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(VelvetSurface)
                    .border(1.dp, SubtleOutline, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.vibe_selector_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompanionVibe.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { vibe ->
                                val selected = vibe == currentVibe
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (selected) IgMagenta.copy(alpha = 0.2f) else ElevatedPlum
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) IgMagenta else SubtleOutline,
                                            RoundedCornerShape(16.dp)
                                        )
                                        .clickable { onSelectVibe(vibe) }
                                        .padding(12.dp)
                                        .testTag("vibe_option_${vibe.name}")
                                ) {
                                    Text(text = "${vibe.emoji} ${vibe.displayLabel}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(text = vibe.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Hindi Voice Feel settings
        item(key = "voice_settings") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(VelvetSurface)
                    .border(1.dp, SubtleOutline, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = IgCoral,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.voice_settings_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                Text(
                    text = "Aawaz Chuno (Natural Indian Hinglish)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                val selectedPersona = VoicePersona.safeValueOf(settings.voiceName)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoicePersona.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { persona ->
                                val active = persona == selectedPersona
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (active) IgCoral.copy(alpha = 0.22f) else ElevatedPlum
                                        )
                                        .border(
                                            1.dp,
                                            if (active) IgCoral else SubtleOutline,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable { onSelectVoicePersona(persona.voiceName) }
                                        .padding(10.dp)
                                        .testTag("voice_persona_${persona.voiceName}")
                                ) {
                                    Text(
                                        text = "${persona.emoji} ${persona.displayLabel}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = persona.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Playback Speed: ${String.format("%.2fx", settings.voiceRate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Slider(
                    value = settings.voiceRate,
                    onValueChange = onRateChange,
                    valueRange = 0.85f..1.20f,
                    colors = SliderDefaults.colors(thumbColor = IgMagenta, activeTrackColor = IgMagenta),
                    modifier = Modifier.testTag("voice_rate_slider")
                )

                Text(
                    text = "Voice Pitch: ${String.format("%.2f", settings.voicePitch)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Slider(
                    value = settings.voicePitch,
                    onValueChange = onPitchChange,
                    valueRange = 0.90f..1.18f,
                    colors = SliderDefaults.colors(thumbColor = IgViolet, activeTrackColor = IgViolet),
                    modifier = Modifier.testTag("voice_pitch_slider")
                )

                val previewPlaying = voiceState.activeMessageId == -999L && voiceState.isPlaying
                val previewLoading = voiceState.activeMessageId == -999L && voiceState.isLoading
                Button(
                    onClick = onTestVoice,
                    colors = ButtonDefaults.buttonColors(containerColor = IgMagenta),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("test_voice_button")
                ) {
                    if (previewLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (previewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            previewLoading -> "Real voice bana rahi hoon…"
                            previewPlaying -> "Playing real voice…"
                            else -> stringResource(R.string.test_voice_button)
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Voice Notes Vault
        if (voiceNotes.isNotEmpty()) {
            item(key = "voice_vault_header") {
                Text(
                    text = "${stringResource(R.string.voice_vault_title)} (${voiceNotes.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            items(items = voiceNotes, key = { "vn_${it.id}" }) { note ->
                val active = voiceState.activeMessageId == note.id && voiceState.isPlaying
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(ElevatedPlum)
                        .border(1.dp, if (active) IgCoral else SubtleOutline, RoundedCornerShape(18.dp))
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onToggleVoicePlay(note) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(AanyaGradients.sendButton),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(if (active) R.string.cd_pause_voice else R.string.cd_play_voice),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = note.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = IgCoral,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "0:${note.voiceDurationSec.coerceAtLeast(1).toString().padStart(2, '0')} • " +
                                    if (note.isFromUser) "Tumhara voice note" else "Aanya • Natural Hinglish Voice",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Shared Playlist section
        if (sharedMusic.isNotEmpty()) {
            item(key = "shared_playlist_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = IgMagenta,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Shared Playlist (${sharedMusic.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
            }
            items(items = sharedMusic, key = { "music_${it.id}" }) { track ->
                val previewKey = "msg_${track.id}"
                val isPlaying = musicState.activeKey == previewKey && musicState.isPlaying
                val isLoading = musicState.activeKey == previewKey && musicState.isLoading
                val senderLabel = if (track.isFromUser) "Tum" else "Aanya"

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(ElevatedPlum)
                        .border(
                            1.dp,
                            if (isPlaying) IgMagenta else SubtleOutline,
                            RoundedCornerShape(18.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("playlist_track_${track.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(IgViolet, IgMagenta))),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!track.musicArtworkUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = track.musicArtworkUrl,
                                contentDescription = track.musicTitle ?: "Song artwork",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(50.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.musicTitle.orEmpty().ifBlank { "Trending Track" },
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.musicArtist.orEmpty().ifBlank { "Artist" }} • $senderLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onToggleMusicPreview(track) }
                            .testTag("playlist_play_${track.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(AanyaGradients.sendButton),
                            contentAlignment = Alignment.Center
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
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenFullSong(track) }
                            .padding(horizontal = 6.dp)
                            .testTag("playlist_full_${track.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(VelvetSurface)
                                .border(0.8.dp, SubtleOutline, CircleShape)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Full",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open full song",
                                tint = IgCoral,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Live Firebase AI status card
        item(key = "live_ai_status_card") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(PreviewBannerBg)
                    .border(1.dp, PreviewBannerBorder, RoundedCornerShape(20.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = PreviewBannerText,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Live Gemini AI connected • Aanya apne mood, emotions, memories, trending songs aur real Hinglish voice notes khud decide aur share karti hai.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PreviewBannerText
                )
            }
        }
    }
}
