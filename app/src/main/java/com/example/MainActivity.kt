package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.ChatMessageEntity
import com.example.data.music.MusicSearchService
import com.example.firebase.configureAppCheck
import com.example.media.ReelLinkHelper
import com.example.model.AanyaOwnMood
import com.example.model.AppTab
import com.example.model.MoodType
import com.example.ui.CompanionViewModel
import com.example.ui.components.MusicShareSheet
import com.example.ui.components.PhotoPreviewDialog
import com.example.ui.components.ReelShareSheet
import com.example.ui.components.SelfieLightboxDialog
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.MemoriesScreen
import com.example.ui.screens.MomentsScreen
import com.example.ui.theme.AanyaTheme
import com.example.ui.theme.ElevatedPlum
import com.example.ui.theme.GlassChrome
import com.example.ui.theme.IgCoral
import com.example.ui.theme.IgMagenta
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.IndiaTime
import android.net.Uri

class MainActivity : ComponentActivity() {
    private var incomingShareIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

        if (intent?.action == Intent.ACTION_SEND) {
            incomingShareIntent = intent
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            AanyaTheme {
                AanyaAppRoot(
                    sharedIntent = incomingShareIntent,
                    onConsumeSharedIntent = { incomingShareIntent = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_SEND) {
            incomingShareIntent = intent
        }
    }

    override fun onStop() {
        // Flush SQLite WAL frames to flash storage on a background thread during background / low-battery shutdown
        val appCtx = applicationContext
        Thread {
            runCatching {
                com.example.data.local.CompanionDatabase.getInstance(appCtx).checkpointNow()
            }
        }.start()
        super.onStop()
    }
}

@Composable
private fun AanyaAppRoot(
    sharedIntent: Intent? = null,
    onConsumeSharedIntent: () -> Unit = {},
    viewModel: CompanionViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val moodLogs by viewModel.moodLogs.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val recordingState by viewModel.recordingState.collectAsStateWithLifecycle()
    val musicState by viewModel.musicState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onGalleryPhotoPicked(uri)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceRecording()
        } else {
            viewModel.showMicPermissionDenied()
        }
    }

    val onPickGalleryPhoto = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val onStartVoiceRecording = {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            viewModel.startVoiceRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(sharedIntent) {
        val incoming = sharedIntent ?: return@LaunchedEffect
        val mime = incoming.type.orEmpty()
        when {
            mime.startsWith("image/") -> {
                val uri = IntentCompat.getParcelableExtra(incoming, Intent.EXTRA_STREAM, Uri::class.java)
                if (uri != null) {
                    viewModel.onGalleryPhotoPicked(uri)
                }
            }
            mime.startsWith("text/") -> {
                val sharedText = incoming.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                if (sharedText.isNotBlank()) {
                    viewModel.handleSharedText(sharedText)
                }
            }
        }
        onConsumeSharedIntent()
    }

    val openReelLink: (ChatMessageEntity) -> Unit = { msg ->
        val rawUrl = msg.reelUrl
        if (!rawUrl.isNullOrBlank()) {
            val safe = ReelLinkHelper.normalizeHttpsUrl(rawUrl)
            if (ReelLinkHelper.isValidShareUrl(safe)) {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safe)))
                }
            }
        }
    }

    val openInstagramReels: () -> Unit = {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, ReelLinkHelper.buildOpenReelsHomeUri()))
        }
    }

    val openFullSong: (ChatMessageEntity) -> Unit = { msg ->
        val title = msg.musicTitle.orEmpty()
        val artist = msg.musicArtist.orEmpty()
        if (title.isNotBlank()) {
            runCatching {
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    MusicSearchService.buildFullSongSearchUri(title, artist)
                )
                context.startActivity(intent)
            }
        }
    }

    val currentUserMood = MoodType.safeValueOf(settings.currentMood)
    val aanyaOwnMood = AanyaOwnMood.safeValueOf(settings.aanyaOwnMood)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    LaunchedEffect(uiState.errorMessage, uiState.activeTab) {
        if (uiState.activeTab == AppTab.CHAT) return@LaunchedEffect
        val err = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        viewModel.clearError()
    }

    BackHandler(enabled = uiState.activeTab != AppTab.CHAT) {
        viewModel.selectTab(AppTab.CHAT)
    }

    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime
    val isKeyboardOpen by remember(density, imeBottom) {
        androidx.compose.runtime.derivedStateOf { imeBottom.getBottom(density) > 0 }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.systemBars,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!isKeyboardOpen) {
                Column(modifier = Modifier.background(GlassChrome)) {
                    HorizontalDivider(thickness = 0.6.dp, color = SubtleOutline)
                    NavigationBar(
                        containerColor = GlassChrome,
                        contentColor = TextPrimary,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            val icon = when (tab) {
                                AppTab.CHAT -> if (selected) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline
                                AppTab.MEMORIES -> if (selected) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder
                                AppTab.MOMENTS -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(imageVector = icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = ElevatedPlum,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    bottom = if (isKeyboardOpen) 0.dp else innerPadding.calculateBottomPadding()
                )
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                when (uiState.activeTab) {
                    AppTab.CHAT -> ChatScreen(
                        messages = messages,
                        externalDraft = uiState.draftMessage,
                        aanyaOwnMood = aanyaOwnMood,
                        aanyaInnerThought = settings.aanyaInnerThought,
                        isTyping = uiState.isTyping,
                        isStickerTrayOpen = uiState.isStickerTrayOpen,
                        activeReactionMessageId = uiState.activeReactionMessageId,
                        voiceState = voiceState,
                        recordingState = recordingState,
                        musicState = musicState,
                        onExternalDraftConsumed = { viewModel.updateDraft("") },
                        onSendText = { viewModel.sendMessage(overrideText = it) },
                        onQuickPrompt = { viewModel.sendMessage(overrideText = it) },
                        onRequestSelfie = viewModel::requestSelfie,
                        onPickGalleryPhoto = onPickGalleryPhoto,
                        onRequestVoice = viewModel::requestVoiceNote,
                        onRequestMusic = viewModel::requestMusic,
                        onOpenMusicSheet = viewModel::openMusicSheet,
                        onOpenReelSheet = { viewModel.openReelSheet() },
                        onRequestReel = viewModel::requestReel,
                        onStartRecording = onStartVoiceRecording,
                        onCancelRecording = viewModel::cancelVoiceRecording,
                        onSendVoiceRecording = viewModel::stopAndSendVoiceNote,
                        onToggleStickerTray = viewModel::toggleStickerTray,
                        onCloseStickerTray = viewModel::closeStickerTray,
                        onSendSticker = viewModel::sendSticker,
                        onToggleVoicePlay = viewModel::toggleVoicePlayback,
                        onToggleMusicPreview = { msg ->
                            viewModel.toggleMusicPreview("msg_${msg.id}", msg.musicPreviewUrl)
                        },
                        onOpenFullSong = openFullSong,
                        onOpenSelfie = viewModel::openLightbox,
                        onOpenReel = openReelLink,
                        onDoubleTapHeart = { viewModel.toggleReaction(it, "❤️") },
                        onLongPressMessage = viewModel::openReactionPicker,
                        onSelectReaction = viewModel::toggleReaction,
                        onDismissReaction = viewModel::dismissReactionPicker,
                        errorMessage = uiState.errorMessage,
                        onDismissError = viewModel::clearError,
                        onRetryLastMessage = viewModel::retryLastUserMessage,
                        onMoodPillClick = { viewModel.setAanyaMindDialogOpen(true) },
                        onResetClick = { viewModel.setResetDialogOpen(true) }
                    )

                    AppTab.MEMORIES -> MemoriesScreen(
                        currentMood = currentUserMood,
                        settings = settings,
                        memories = memories,
                        moodLogs = moodLogs,
                        isAddDialogOpen = uiState.isAddMemoryDialogOpen,
                        onCheckInMood = viewModel::checkInMood,
                        onOpenAddDialog = { viewModel.setAddMemoryDialogOpen(true) },
                        onCloseAddDialog = { viewModel.setAddMemoryDialogOpen(false) },
                        onAddMemory = viewModel::addMemory,
                        onDeleteMemory = viewModel::deleteMemory
                    )

                    AppTab.MOMENTS -> MomentsScreen(
                        messages = messages,
                        settings = settings,
                        voiceState = voiceState,
                        musicState = musicState,
                        onOpenSelfie = viewModel::openLightbox,
                        onOpenReel = openReelLink,
                        onToggleVoicePlay = viewModel::toggleVoicePlayback,
                        onToggleMusicPreview = { msg ->
                            viewModel.toggleMusicPreview("msg_${msg.id}", msg.musicPreviewUrl)
                        },
                        onOpenFullSong = openFullSong,
                        onSelectVibe = viewModel::updateVibe,
                        onSelectVoicePersona = viewModel::updateVoiceName,
                        onRateChange = viewModel::updateVoiceRate,
                        onPitchChange = viewModel::updateVoicePitch,
                        onTestVoice = viewModel::testVoicePreview
                    )
                }
            }
        }
    }

    uiState.pendingPhotoPath?.let { path ->
        PhotoPreviewDialog(
            photoPath = path,
            onSend = viewModel::sendPendingPhoto,
            onDismiss = viewModel::cancelPendingPhoto
        )
    }

    uiState.lightboxMessage?.let { photo ->
        SelfieLightboxDialog(
            message = photo,
            onToggleHeart = {
                viewModel.toggleReaction(photo, "❤️")
                viewModel.openLightbox(
                    photo.copy(reactionEmoji = if (photo.reactionEmoji == "❤️") null else "❤️")
                )
            },
            onDismiss = viewModel::closeLightbox
        )
    }

    if (uiState.isMusicSheetOpen) {
        MusicShareSheet(
            query = uiState.musicSearchQuery,
            activeFilter = uiState.musicFilter,
            results = uiState.musicResults,
            isLoading = uiState.isSearchingMusic,
            musicState = musicState,
            onQueryChange = viewModel::updateMusicSearchQuery,
            onSelectFilter = viewModel::selectMusicFilter,
            onTogglePreview = { track ->
                viewModel.toggleMusicPreview("sheet_${track.id}", track.previewUrl)
            },
            onSendTrack = viewModel::sendMusicTrack,
            onDismiss = viewModel::closeMusicSheet
        )
    }

    if (uiState.isReelSheetOpen) {
        ReelShareSheet(
            initialUrl = uiState.pendingReelUrl,
            onOpenInstagramReels = openInstagramReels,
            onSendMoodReel = viewModel::sendMoodReel,
            onSendReel = viewModel::sendReel,
            onDismiss = viewModel::closeReelSheet
        )
    }

    if (uiState.isResetDialogOpen) {
        val photoCount = messages.count { it.messageType == "PHOTO" || it.messageType == "SELFIE" }
        val voiceCount = messages.count { it.messageType == "VOICE_NOTE" }
        val lastBackupLabel = uiState.lastBackupTime?.let {
            "${IndiaTime.formatDateSeparatorIst(it)}, ${IndiaTime.formatClockWithTagIst(it)}"
        } ?: "Abhi auto-saved"

        AlertDialog(
            onDismissRequest = { viewModel.setResetDialogOpen(false) },
            containerColor = ElevatedPlum,
            title = {
                Text(
                    text = "🔒 Chat History Safe Vault",
                    color = TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Phone ki battery dead hone, restart ya app update ke baad bhi tumhari saari baatein, photos, voice notes aur memories permanently safe rahengi (FULL disk sync + dual auto-backup ON hai).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "• Messages saved: ${messages.size}\n• Memories: ${memories.size}\n• Photos: $photoCount  •  Voice notes: $voiceCount\n• Last backup: $lastBackupLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.saveManualBackup() },
                    colors = ButtonDefaults.buttonColors(containerColor = IgMagenta),
                    modifier = Modifier.testTag("save_backup_button")
                ) {
                    Text("Backup Save Karo")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = viewModel::restoreHistoryBackup) {
                        Text("Restore", color = IgCoral)
                    }
                    TextButton(onClick = { viewModel.setResetDialogOpen(false) }) {
                        Text("Close", color = TextSecondary)
                    }
                }
            }
        )
    }

    if (uiState.showAanyaMindDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.setAanyaMindDialogOpen(false) },
            containerColor = ElevatedPlum,
            title = {
                Text(
                    text = "${aanyaOwnMood.emoji} Aanya abhi ${aanyaOwnMood.label} hai",
                    color = TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "\"${settings.aanyaInnerThought}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Energy", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("${settings.aanyaEnergy}%", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                        LinearProgressIndicator(
                            progress = { settings.aanyaEnergy / 100f },
                            color = IgCoral,
                            trackColor = ObsidianBg,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Closeness", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("${settings.aanyaCloseness}%", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                        LinearProgressIndicator(
                            progress = { settings.aanyaCloseness / 100f },
                            color = IgMagenta,
                            trackColor = ObsidianBg,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Har message ke saath Aanya apna mood, energy aur feelings khud update karti hai (Live Gemini AI).",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.setAanyaMindDialogOpen(false) },
                    colors = ButtonDefaults.buttonColors(containerColor = IgMagenta)
                ) {
                    Text("Cute!")
                }
            }
        )
    }
}
