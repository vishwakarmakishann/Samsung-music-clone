package com.example.smusic.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.platform.LocalContext
import com.example.smusic.data.QueueAddOrder
import com.example.smusic.data.QueuePlaybackMode
import com.example.smusic.data.model.PlaylistItem
import com.example.smusic.data.model.Track
import com.example.smusic.util.PlaylistM3uHelper
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.smusic.data.ThemeMode
import com.example.smusic.data.UserSettings
import com.example.smusic.data.model.LibraryTab
import com.example.smusic.ui.components.OneUiCheckCircle
import com.example.smusic.ui.components.SamsungIcons
import com.example.smusic.ui.theme.LocalSamsungPalette
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class SettingsPage {
    MAIN,
    SLEEP_TIMER,
    MANAGE_TABS,
    QUEUE_SETTINGS,
    MANAGE_PLAYLISTS,
    ABOUT,
}

/**
 * Samsung Music 16.2.46.0 Settings screen matching Light & Dark One UI grouped cards:
 * - Playback: Sleep timer, Play speed (0.5x–2.0x), Crossfade (Off–5s), Skip silence, Lock screen, Music w/ screen off
 * - Playlists: Queue settings, Don't allow duplicate songs, Manage playlists (M3U Import/Export)
 * - General: Manage tabs (core locked + Genres/Composers), Dark mode, Allow external devices
 * - Privacy: Permissions, About Samsung Music (full-screen page)
 */
@Composable
fun SettingsScreen(
    settings: UserSettings,
    sleepTimerEndMs: Long,
    libraryTracks: List<Track> = emptyList(),
    userPlaylists: List<PlaylistItem> = emptyList(),
    onBack: () -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onCrossfadeSecondsChange: (Int) -> Unit = {},
    onSkipSilenceChange: (Boolean) -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onControlFromLockScreenChange: (Boolean) -> Unit = {},
    onMusicWithScreenOffChange: (Boolean) -> Unit = {},
    onQueuePlaybackModeChange: (QueuePlaybackMode) -> Unit = {},
    onQueueAddOrderChange: (QueueAddOrder) -> Unit = {},
    onDontAllowDuplicatesChange: (Boolean) -> Unit = {},
    onAllowExternalDevicesChange: (Boolean) -> Unit = {},
    onImportPlaylistResult: (String, List<Long>) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit = {},
    onSetSleepTimerMinutes: (Int) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onToggleTab: (LibraryTab) -> Unit,
    onMoveTab: (Int, Int) -> Unit,
    onOpenPermissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(SettingsPage.MAIN) }
    var showDarkModeDialog by remember { mutableStateOf(false) }
    var showCustomTimerDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showLicenseDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = PlaylistM3uHelper.importPlaylist(context, uri, libraryTracks)
            if (result != null && result.matchedTrackIds.isNotEmpty()) {
                onImportPlaylistResult(result.playlistName, result.matchedTrackIds)
            } else {
                onShowToast("No matching tracks found in playlist file")
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = PlaylistM3uHelper.exportPlaylists(context, uri, userPlaylists)
            onShowToast(if (ok) "Playlists exported" else "Export failed")
        }
    }

    LaunchedEffect(sleepTimerEndMs) {
        while (sleepTimerEndMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
        nowMs = System.currentTimeMillis()
    }

    val remainingMs = (sleepTimerEndMs - nowMs).coerceAtLeast(0L)
    val sleepSummary = if (remainingMs > 0L) {
        val totalSec = (remainingMs / 1000L).toInt()
        val m = totalSec / 60
        val s = totalSec % 60
        if (m >= 60) "%d:%02d:%02d".format(m / 60, m % 60, s) else "%d:%02d".format(m, s)
    } else {
        "Off"
    }

    BackHandler {
        if (page != SettingsPage.MAIN) {
            page = SettingsPage.MAIN
        } else {
            onBack()
        }
    }

    val palette = LocalSamsungPalette.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.outerBackground)
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(72.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (page != SettingsPage.MAIN) page = SettingsPage.MAIN else onBack()
                },
            ) {
                Icon(
                    imageVector = SamsungIcons.Back,
                    contentDescription = "Back",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(25.dp),
                )
            }
            Text(
                text = when (page) {
                    SettingsPage.MAIN -> "Samsung Music settings"
                    SettingsPage.SLEEP_TIMER -> "Sleep timer"
                    SettingsPage.MANAGE_TABS -> "Manage tabs"
                    SettingsPage.QUEUE_SETTINGS -> "Queue settings"
                    SettingsPage.MANAGE_PLAYLISTS -> "Manage playlists"
                    SettingsPage.ABOUT -> ""
                },
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (page == SettingsPage.ABOUT) {
                IconButton(onClick = { showInfoDialog = true }) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .border(1.5.dp, palette.textPrimary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "i",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                        )
                    }
                }
            }
        }

        AnimatedContent(
            targetState = page,
            transitionSpec = {
                if (targetState == SettingsPage.MAIN) {
                    (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(160)))
                } else {
                    (slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(160)))
                }
            },
            label = "settings_subpage",
        ) { targetPage ->
            when (targetPage) {
                SettingsPage.MAIN -> SettingsMainContent(
                    settings = settings,
                    sleepSummary = sleepSummary,
                    onOpenSleepTimer = { page = SettingsPage.SLEEP_TIMER },
                    onPlaybackSpeedChange = onPlaybackSpeedChange,
                    onCrossfadeSecondsChange = onCrossfadeSecondsChange,
                    onSkipSilenceChange = onSkipSilenceChange,
                    onControlFromLockScreenChange = onControlFromLockScreenChange,
                    onMusicWithScreenOffChange = onMusicWithScreenOffChange,
                    onOpenQueueSettings = { page = SettingsPage.QUEUE_SETTINGS },
                    onDontAllowDuplicatesChange = onDontAllowDuplicatesChange,
                    onOpenManagePlaylists = { page = SettingsPage.MANAGE_PLAYLISTS },
                    onOpenManageTabs = { page = SettingsPage.MANAGE_TABS },
                    onOpenDarkMode = { showDarkModeDialog = true },
                    onAllowExternalDevicesChange = onAllowExternalDevicesChange,
                    onOpenPermissions = onOpenPermissions,
                    onOpenAbout = { page = SettingsPage.ABOUT },
                )

                SettingsPage.SLEEP_TIMER -> SleepTimerPage(
                    isTimerActive = remainingMs > 0L,
                    remainingMs = remainingMs,
                    onSelectMinutes = { mins ->
                        onSetSleepTimerMinutes(mins)
                        page = SettingsPage.MAIN
                    },
                    onCustomClick = { showCustomTimerDialog = true },
                )

                SettingsPage.MANAGE_TABS -> ManageTabsPage(
                    settings = settings,
                    onToggleTab = onToggleTab,
                    onMoveTab = onMoveTab,
                )

                SettingsPage.QUEUE_SETTINGS -> QueueSettingsPage(
                    settings = settings,
                    onPlaybackModeChange = onQueuePlaybackModeChange,
                    onAddOrderChange = onQueueAddOrderChange,
                )

                SettingsPage.MANAGE_PLAYLISTS -> ManagePlaylistsPage(
                    userPlaylistCount = userPlaylists.size,
                    onImportClick = {
                        importLauncher.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "text/plain", "*/*"))
                    },
                    onExportClick = {
                        if (userPlaylists.isEmpty()) {
                            onShowToast("No playlists to export")
                        } else {
                            exportLauncher.launch("samsung_music_playlists.m3u8")
                        }
                    },
                )

                SettingsPage.ABOUT -> AboutPage(
                    onTermsClick = {
                        showLicenseDialog = "Terms and Conditions" to
                            "This app is an offline local music player. All audio files, playlists, favorites, and settings stay solely on your device with no network tracking, accounts, or ads."
                    },
                    onLicensesClick = {
                        showLicenseDialog = "Open source licenses" to
                            "Built with AndroidX Compose, Material 3, AndroidX Media3 ExoPlayer & MediaSession, and Kotlin Coroutines (Apache License 2.0)."
                    },
                )
            }
        }
    }

    if (showDarkModeDialog) {
        DarkModeDialog(
            selected = settings.themeMode,
            onDismiss = { showDarkModeDialog = false },
            onSelect = { mode ->
                onThemeModeChange(mode)
                showDarkModeDialog = false
            },
        )
    }

    if (showInfoDialog) {
        InfoTextDialog(
            title = "App info",
            body = "Samsung Music\nLocal offline player · Version 1.0\nZero ads, zero cloud tracking.",
            onDismiss = { showInfoDialog = false },
        )
    }

    showLicenseDialog?.let { (t, b) ->
        InfoTextDialog(title = t, body = b, onDismiss = { showLicenseDialog = null })
    }

    if (showCustomTimerDialog) {
        CustomSleepTimerDialog(
            onDismiss = { showCustomTimerDialog = false },
            onConfirm = { mins ->
                showCustomTimerDialog = false
                onSetSleepTimerMinutes(mins)
                page = SettingsPage.MAIN
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsMainContent(
    settings: UserSettings,
    sleepSummary: String,
    onOpenSleepTimer: () -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onCrossfadeSecondsChange: (Int) -> Unit,
    onSkipSilenceChange: (Boolean) -> Unit,
    onControlFromLockScreenChange: (Boolean) -> Unit,
    onMusicWithScreenOffChange: (Boolean) -> Unit,
    onOpenQueueSettings: () -> Unit,
    onDontAllowDuplicatesChange: (Boolean) -> Unit,
    onOpenManagePlaylists: () -> Unit,
    onOpenManageTabs: () -> Unit,
    onOpenDarkMode: () -> Unit,
    onAllowExternalDevicesChange: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val enabledTabsSummary = remember(settings.enabledTabs) {
        settings.enabledTabs.joinToString(", ") { it.label }
    }
    val inactiveTrack = if (palette.isDark) Color(0xFF3E3E44) else Color(0xFFDADAE0)
    val thumbFill = if (palette.isDark) Color(0xFF101014) else Color.White

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item(key = "sec_playback") {
            SettingsSectionLabel("Playback")
            SettingsCard {
                SettingsRow(
                    title = "Sleep timer",
                    subtitle = sleepSummary,
                    subtitleIsBlue = true,
                    onClick = onOpenSleepTimer,
                )
                SettingsDivider()
                // Play speed slider (0.5x – 2.0x)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                ) {
                    Text(text = "Play speed", fontSize = 17.sp, color = palette.textPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "%.1fx".format(settings.playbackSpeed),
                        fontSize = 13.sp,
                        color = palette.accentBlue,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Slider(
                        value = settings.playbackSpeed,
                        onValueChange = { raw ->
                            val snapped = ((raw * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.0f)
                            onPlaybackSpeedChange(snapped)
                        },
                        valueRange = 0.5f..2.0f,
                        steps = 14,
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(thumbFill, CircleShape)
                                    .border(2.5.dp, palette.accentBlue, CircleShape),
                            )
                        },
                        track = { sliderState ->
                            val fraction = sliderState.coercedValueAsFraction.coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(inactiveTrack),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.accentBlue),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SettingsDivider()
                // Crossfade between tracks slider (Off, 1s – 5s)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                ) {
                    Text(text = "Crossfade between tracks", fontSize = 17.sp, color = palette.textPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (settings.crossfadeSeconds == 0) "Off" else "${settings.crossfadeSeconds}s",
                        fontSize = 13.sp,
                        color = palette.accentBlue,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Slider(
                        value = settings.crossfadeSeconds.toFloat(),
                        onValueChange = { raw -> onCrossfadeSecondsChange(raw.roundToInt().coerceIn(0, 5)) },
                        valueRange = 0f..5f,
                        steps = 4,
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(thumbFill, CircleShape)
                                    .border(2.5.dp, palette.accentBlue, CircleShape),
                            )
                        },
                        track = { sliderState ->
                            val fraction = sliderState.coercedValueAsFraction.coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(inactiveTrack),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.accentBlue),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Skip silence between tracks",
                    checked = settings.skipSilenceEnabled,
                    onCheckedChange = onSkipSilenceChange,
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Control music from Lock screen",
                    checked = settings.controlFromLockScreen,
                    onCheckedChange = onControlFromLockScreenChange,
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Music with screen off",
                    subtitle = "Play music from the Lock screen when your headphones are connected and the screen is off.",
                    checked = settings.musicWithScreenOff,
                    onCheckedChange = onMusicWithScreenOffChange,
                )
            }
        }

        item(key = "sec_playlists") {
            SettingsSectionLabel("Playlists")
            SettingsCard {
                SettingsRow(
                    title = "Queue settings",
                    subtitle = settings.queuePlaybackMode.label,
                    subtitleIsBlue = true,
                    onClick = onOpenQueueSettings,
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Don't allow duplicate songs",
                    subtitle = "Don't allow duplicates in queue",
                    checked = settings.dontAllowDuplicates,
                    onCheckedChange = onDontAllowDuplicatesChange,
                )
                SettingsDivider()
                SettingsRow(
                    title = "Manage playlists",
                    subtitle = null,
                    subtitleIsBlue = false,
                    onClick = onOpenManagePlaylists,
                )
            }
        }

        item(key = "sec_general") {
            SettingsSectionLabel("General")
            SettingsCard {
                SettingsRow(
                    title = "Manage tabs",
                    subtitle = enabledTabsSummary,
                    subtitleIsBlue = true,
                    onClick = onOpenManageTabs,
                )
                SettingsDivider()
                SettingsRow(
                    title = "Dark mode",
                    subtitle = settings.themeMode.label,
                    subtitleIsBlue = true,
                    onClick = onOpenDarkMode,
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Allow external devices to start playback",
                    checked = settings.allowExternalDevices,
                    onCheckedChange = onAllowExternalDevicesChange,
                )
            }
        }

        item(key = "sec_privacy") {
            SettingsSectionLabel("Privacy")
            SettingsCard {
                SettingsRow(
                    title = "Permissions",
                    subtitle = null,
                    subtitleIsBlue = false,
                    onClick = onOpenPermissions,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            SettingsCard {
                SettingsRow(
                    title = "About Samsung Music",
                    subtitle = null,
                    subtitleIsBlue = false,
                    onClick = onOpenAbout,
                )
            }
        }
    }
}

@Composable
private fun SleepTimerPage(
    isTimerActive: Boolean,
    remainingMs: Long,
    onSelectMinutes: (Int) -> Unit,
    onCustomClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val options = remember {
        listOf(
            0 to "Off",
            30 to "30 minutes",
            60 to "1 hour",
            90 to "1 hour 30 minutes",
            120 to "2 hours",
        )
    }
    val activeMinutes = if (isTimerActive) (remainingMs / 60_000L).toInt().coerceAtLeast(1) else 0

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(4.dp))
        SettingsCard {
            options.forEach { (mins, label) ->
                val selected = (mins == 0 && !isTimerActive) || (mins > 0 && isTimerActive && kotlin.math.abs(activeMinutes - mins) <= 1)
                RadioSettingRow(
                    label = label,
                    selected = selected,
                    onClick = { onSelectMinutes(mins) },
                )
                SettingsDivider()
            }
            val isCustomSelected = isTimerActive && options.none { (mins, _) -> mins > 0 && kotlin.math.abs(activeMinutes - mins) <= 1 }
            RadioSettingRow(
                label = if (isCustomSelected) "Custom ($activeMinutes min left)" else "Custom",
                selected = isCustomSelected,
                onClick = onCustomClick,
            )
        }
    }
}

@Composable
private fun ManageTabsPage(
    settings: UserSettings,
    onToggleTab: (LibraryTab) -> Unit,
    onMoveTab: (Int, Int) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val rowStepPx = with(LocalDensity.current) { 58.dp.toPx() }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(4.dp))
        SettingsCard {
            settings.tabOrder.forEachIndexed { idx, tab ->
                val checked = tab in settings.enabledTabs || tab.isLocked
                val isLockedOrOnly = tab.isLocked || (checked && settings.enabledTabs.size <= 1)
                val isDragged = idx == draggedIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .zIndex(if (isDragged) 2f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragged) dragAccumY else 0f
                            alpha = if (isDragged) 0.92f else 1f
                        }
                        .background(palette.cardBackground)
                        .clickable(enabled = !isLockedOrOnly) { onToggleTab(tab) }
                        .padding(start = 20.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OneUiCheckCircle(
                        checked = checked,
                        accentColor = if (isLockedOrOnly) palette.accentBlue.copy(alpha = 0.45f) else palette.accentBlue,
                        uncheckedBorderColor = palette.textSecondary.copy(alpha = 0.7f),
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text(
                        text = tab.label,
                        fontSize = 17.sp,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .pointerInput(settings.tabOrder.size) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        draggedIndex = idx
                                        dragAccumY = 0f
                                    },
                                    onDragEnd = {
                                        draggedIndex = -1
                                        dragAccumY = 0f
                                    },
                                    onDragCancel = {
                                        draggedIndex = -1
                                        dragAccumY = 0f
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        if (draggedIndex < 0) return@detectVerticalDragGestures
                                        dragAccumY += dragAmount
                                        if (dragAccumY > rowStepPx * 0.65f && draggedIndex < settings.tabOrder.lastIndex) {
                                            onMoveTab(draggedIndex, draggedIndex + 1)
                                            draggedIndex++
                                            dragAccumY -= rowStepPx
                                        } else if (dragAccumY < -rowStepPx * 0.65f && draggedIndex > 0) {
                                            onMoveTab(draggedIndex, draggedIndex - 1)
                                            draggedIndex--
                                            dragAccumY += rowStepPx
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = SamsungIcons.ReorderChevrons,
                            contentDescription = "Reorder",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (idx != settings.tabOrder.lastIndex) {
                    SettingsDivider()
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(title: String) {
    val palette = LocalSamsungPalette.current
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = palette.textSecondary,
        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val palette = LocalSamsungPalette.current
    Surface(
        color = palette.cardBackground,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsDivider() {
    val palette = LocalSamsungPalette.current
    HorizontalDivider(
        color = palette.divider,
        thickness = 0.6.dp,
        modifier = Modifier.padding(horizontal = 22.dp),
    )
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String?,
    subtitleIsBlue: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 16.dp),
    ) {
        Text(
            text = title,
            fontSize = 17.sp,
            color = palette.textPrimary,
        )
        if (!subtitle.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = if (subtitleIsBlue) palette.accentBlue else palette.textSecondary,
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(start = 22.dp, end = 33.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 17.sp,
                color = palette.textPrimary,
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = palette.textSecondary,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        OneUiSwitch(
            checked = checked,
            isDark = palette.isDark,
        )
    }
}

/**
 * Pixel-exact Samsung One UI switch measured from Samsung Music 16.2.46.0:
 * - Track: 32dp x 20dp rounded pill (#387AFF ON / #636368 OFF dark / #B8B8BE OFF light)
 * - Thumb: 16dp solid #FCFCFF circle inset 2dp inside the track (no overhang, no border)
 */
@Composable
private fun OneUiSwitch(
    checked: Boolean,
    isDark: Boolean,
) {
    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> Color(0xFF387AFF)
            isDark -> Color(0xFF636368)
            else -> Color(0xFFB8B8BE)
        },
        animationSpec = tween(160),
        label = "oneui_switch_track",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 14.dp else 2.dp,
        animationSpec = tween(160),
        label = "oneui_switch_thumb",
    )
    Box(
        modifier = Modifier
            .width(32.dp)
            .height(20.dp)
            .clip(CircleShape)
            .background(trackColor),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(16.dp)
                .clip(CircleShape)
                .background(Color(0xFFFCFCFF)),
        )
    }
}

@Composable
private fun RadioSettingRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .border(
                    width = if (selected) 2.dp else 1.5.dp,
                    color = if (selected) palette.accentBlue else palette.textSecondary.copy(alpha = 0.7f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(palette.accentBlue),
                )
            }
        }
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = label,
            fontSize = 17.sp,
            color = palette.textPrimary,
        )
    }
}

@Composable
private fun DarkModeDialog(
    selected: ThemeMode,
    onDismiss: () -> Unit,
    onSelect: (ThemeMode) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = null, indication = null, onClick = onDismiss)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.cardBackground,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = null, indication = null, onClick = {}),
            ) {
                Column(modifier = Modifier.padding(top = 20.dp, bottom = 10.dp)) {
                    Text(
                        text = "Dark mode",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                    )
                    ThemeMode.entries.forEach { mode ->
                        RadioSettingRow(
                            label = mode.label,
                            selected = mode == selected,
                            onClick = { onSelect(mode) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomSleepTimerDialog(
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    var text by remember { mutableStateOf("45") }
    val minutes = text.toIntOrNull()?.takeIf { it in 1..480 }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = null, indication = null, onClick = onDismiss)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.cardBackground,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = null, indication = null, onClick = {}),
            ) {
                Column(modifier = Modifier.padding(top = 24.dp, bottom = 14.dp)) {
                    Text(
                        text = "Custom sleep timer (minutes)",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    BasicTextField(
                        value = text,
                        onValueChange = { next -> text = next.filter { it.isDigit() }.take(3) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(fontSize = 17.sp, color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.accentBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .height(1.6.dp)
                            .background(palette.accentBlue),
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Cancel", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(palette.divider),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clickable(enabled = minutes != null) { minutes?.let(onConfirm) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Set",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary.copy(alpha = if (minutes != null) 1f else 0.35f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueSettingsPage(
    settings: UserSettings,
    onPlaybackModeChange: (QueuePlaybackMode) -> Unit,
    onAddOrderChange: (QueueAddOrder) -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val addOrderEnabled = settings.queuePlaybackMode == QueuePlaybackMode.PLAY_SELECTED
    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSectionLabel("Playback mode")
        Text(
            text = "This will replace your current playlist with the playlist for the track you select.\nThis will add the tracks you select to the current queue.",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        SettingsCard {
            QueuePlaybackMode.entries.forEachIndexed { i, mode ->
                RadioSettingRow(
                    label = mode.label,
                    selected = settings.queuePlaybackMode == mode,
                    onClick = { onPlaybackModeChange(mode) },
                )
                if (i != QueuePlaybackMode.entries.lastIndex) SettingsDivider()
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        SettingsSectionLabel("Add order")
        Text(
            text = "Select where new tracks are added to the current queue. This only applies for Play selected track mode.",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        SettingsCard {
            QueueAddOrder.entries.forEachIndexed { i, order ->
                Box(modifier = Modifier.graphicsLayer { alpha = if (addOrderEnabled) 1f else 0.42f }) {
                    RadioSettingRow(
                        label = order.label,
                        selected = settings.queueAddOrder == order,
                        onClick = { if (addOrderEnabled) onAddOrderChange(order) },
                    )
                }
                if (i != QueueAddOrder.entries.lastIndex) SettingsDivider()
            }
        }
    }
}

@Composable
private fun ManagePlaylistsPage(
    userPlaylistCount: Int,
    onImportClick: () -> Unit,
    onExportClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(4.dp))
        SettingsCard {
            SettingsRow(
                title = "Import playlists",
                subtitle = "Get other playlists from your internal storage.",
                subtitleIsBlue = false,
                onClick = onImportClick,
            )
            SettingsDivider()
            SettingsRow(
                title = "Export my playlists",
                subtitle = if (userPlaylistCount == 0) "Save your playlists to internal storage." else "Save $userPlaylistCount playlists to internal storage.",
                subtitleIsBlue = false,
                onClick = onExportClick,
            )
        }
    }
}

@Composable
private fun AboutPage(
    onTermsClick: () -> Unit,
    onLicensesClick: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    val pillBg = if (palette.isDark) Color(0xFF28282D) else Color(0xFFE4E4E9)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(34.dp))
        Text(
            text = "Samsung Music",
            fontSize = 26.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Version 1.0 (Local Offline)",
            fontSize = 14.sp,
            color = palette.textSecondary,
        )
        Spacer(modifier = Modifier.height(22.dp))
        val context = LocalContext.current
        val appIconBitmap = remember(context) {
            runCatching {
                context.packageManager.getApplicationIcon(context.packageName)
                    .toBitmap(192, 192)
                    .asImageBitmap()
            }.getOrNull()
        }
        if (appIconBitmap != null) {
            Image(
                bitmap = appIconBitmap,
                contentDescription = "App icon",
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(pillBg)
                .clickable(onClick = onTermsClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Terms and Conditions",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(pillBg)
                .clickable(onClick = onLicensesClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Open source licenses",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
            )
        }
        Spacer(modifier = Modifier.height(52.dp))
    }
}

@Composable
private fun InfoTextDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
) {
    val palette = LocalSamsungPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.cardBackground,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "OK",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accentBlue,
                    modifier = Modifier
                        .align(Alignment.End)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}
