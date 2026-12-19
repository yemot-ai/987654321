package com.yemot.offlinemusic

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yemot.offlinemusic.data.db.SongEntity
import com.yemot.offlinemusic.ui.MainViewModel
import com.yemot.offlinemusic.ui.components.MiniPlayerBar
import com.yemot.offlinemusic.ui.screens.*
import com.yemot.offlinemusic.ui.theme.LocalMusicColors
import com.yemot.offlinemusic.ui.theme.OfflineMusicTheme
import dagger.hilt.android.AndroidEntryPoint

private data class NavTab(val label: String, val icon: ImageVector)

private val BOTTOM_TABS = listOf(
    NavTab("בית", Icons.Default.Home),
    NavTab("טעימות", Icons.Default.Explore),
    NavTab("ספרייה", Icons.Default.LibraryMusic),
    NavTab("תיקיות", Icons.Default.Folder),
    NavTab("זמרים", Icons.Default.Person)
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: MainViewModel = hiltViewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                OfflineMusicTheme(
                    accentHex = settings.accentColorHex,
                    backgroundMode = settings.backgroundMode
                ) {
                    MainAppShell(vm)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAppShell(vm: MainViewModel) {
    val colors = LocalMusicColors.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val allSongs by vm.allSongs.collectAsStateWithLifecycle()
    val favoriteSongs by vm.favoriteSongs.collectAsStateWithLifecycle()
    val recentlyAdded by vm.recentlyAdded.collectAsStateWithLifecycle()
    val mostPlayed by vm.mostPlayed.collectAsStateWithLifecycle()
    val songsWithLyrics by vm.songsWithLyrics.collectAsStateWithLifecycle()
    val lastPlayed by vm.lastPlayedSong.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val models by vm.installedModels.collectAsStateWithLifecycle()
    val ratings by vm.artistRatings.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val searchState by vm.searchState.collectAsStateWithLifecycle()
    val engineProgress by vm.engineProgress.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showFullPlayer by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var editingSong by remember { mutableStateOf<SongEntity?>(null) }
    var sheetSong by remember { mutableStateOf<SongEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.toastMessage.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    // Audio permission launcher (no INTERNET requested anywhere)
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { vm.scanLibrary() }

    LaunchedEffect(Unit) {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    // SAF picker for importing .onnx models offline
    val modelPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importOnnxModel(uri)
    }

    // Song 3-dot Bottom Sheet
    if (sheetSong != null) {
        val target = sheetSong!!
        ModalBottomSheet(
            onDismissRequest = { sheetSong = null },
            containerColor = colors.surfaceCard,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(Modifier.padding(bottom = 28.dp)) {
                ListItem(
                    headlineContent = { Text("תמלל שיר זה (אופליין)", color = colors.accent) },
                    leadingContent = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = colors.accent) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    colors = ListItemDefaults.colors(containerColor = colors.surfaceCard)
                )
                TextButton(
                    onClick = { vm.requestTranscribeSong(target); sheetSong = null },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) { Text("הפעל תמלול", color = colors.accent) }
                TextButton(
                    onClick = { editingSong = target; sheetSong = null },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) { Text("ערוך מילים ידנית", color = colors.textPrimary) }
                TextButton(
                    onClick = { vm.toggleFavorite(target); sheetSong = null },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) { Text(if (target.isFavorite) "הסר מאהבתי" else "הוסף לאהבתי", color = colors.textPrimary) }
                TextButton(
                    onClick = { vm.deleteLyrics(target.id); sheetSong = null },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) { Text("מחק מילים שמורות", color = colors.textSecondary) }
            }
        }
    }

    // Full-screen overlays
    if (editingSong != null) {
        val target = editingSong!!
        val lines by vm.observeLyricsFor(target.id).collectAsStateWithLifecycle(initialValue = emptyList())
        LyricsEditorScreen(
            song = target,
            initialLines = lines,
            onSave = { vm.saveEditedLyrics(target.id, it) },
            onClose = { editingSong = null }
        )
        return
    }

    if (showSettings) {
        SettingsAndModelsScreen(
            settings = settings,
            installedModels = models,
            onSelectAccent = vm::setAccentColor,
            onSelectBgMode = vm::setBackgroundMode,
            onToggleDynamicCover = vm::setDynamicCoverColor,
            onToggleHaptics = vm::setHaptics,
            onToggleAutoTranscribe = vm::setAutoTranscribe,
            onToggleChargingOnly = vm::setChargingOnly,
            onSelectSpeedMode = vm::setSpeedMode,
            onImportModelClick = { modelPickerLauncher.launch(arrayOf("*/*")) },
            onDeleteModel = vm::deleteOnnxModel,
            onTranscribeAll = vm::transcribeEntireLibrary,
            onClose = { showSettings = false }
        )
        return
    }

    if (showSearch) {
        SearchScreen(
            searchState = searchState,
            currentSongId = playback.currentSong?.id,
            onQueryChange = vm::runSearch,
            onPlaySong = { song, seekMs ->
                vm.playSongList(listOf(song), 0, false)
                if (seekMs > 0) vm.seekTo(seekMs)
                showSearch = false
                showFullPlayer = true
            },
            onClose = { showSearch = false }
        )
        return
    }

    if (showFullPlayer && playback.currentSong != null) {
        val cur = playback.currentSong!!
        val lyrics by vm.observeLyricsFor(cur.id).collectAsStateWithLifecycle(initialValue = emptyList())
        FullPlayerScreen(
            playback = playback,
            lyrics = lyrics,
            lyricsFontSizeSp = settings.lyricsFontSizeSp,
            engineProgress = engineProgress,
            onClose = { showFullPlayer = false },
            onTogglePlay = vm::togglePlayPause,
            onSeek = vm::seekTo,
            onNext = vm::skipNext,
            onPrev = vm::skipPrevious,
            onToggleShuffle = vm::toggleShuffle,
            onCycleRepeat = vm::cycleRepeatMode,
            onCycleSpeed = vm::cyclePlaybackSpeed,
            onToggleLike = vm::toggleFavorite,
            onSleepTimer = vm::setSleepTimer,
            onTranscribe = { vm.requestTranscribeSong(it) },
            onOpenEditor = { editingSong = it },
            onAdjustLyricsFont = vm::adjustLyricsFont,
            onSelectQueueIndex = { idx -> vm.playSongList(playback.queue, idx, false) }
        )
        return
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(modifier = Modifier.background(colors.background).navigationBarsPadding()) {
                playback.currentSong?.let { cur ->
                    MiniPlayerBar(
                        song = cur,
                        isPlaying = playback.isPlaying,
                        progressFraction = playback.positionMs.toFloat() / playback.durationMs.coerceAtLeast(1L),
                        onExpand = { showFullPlayer = true },
                        onTogglePlay = vm::togglePlayPause,
                        onNext = vm::skipNext,
                        onPrev = vm::skipPrevious,
                        onToggleLike = { vm.toggleFavorite(cur) }
                    )
                }
                NavigationBar(containerColor = colors.surfaceCard) {
                    BOTTOM_TABS.forEachIndexed { idx, tab ->
                        val active = selectedTab == idx
                        NavigationBarItem(
                            selected = active,
                            onClick = { selectedTab = idx },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.accent,
                                selectedTextColor = colors.accent,
                                indicatorColor = colors.accent.copy(alpha = 0.16f),
                                unselectedIconColor = colors.textSecondary,
                                unselectedTextColor = colors.textSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { pad ->
        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
            when (selectedTab) {
                0 -> HomeScreen(
                    allSongs = allSongs,
                    recentlyAdded = recentlyAdded,
                    mostPlayed = mostPlayed,
                    songsWithLyrics = songsWithLyrics,
                    lastPlayed = lastPlayed,
                    currentSongId = playback.currentSong?.id,
                    modelsCount = models.size,
                    onPlayList = vm::playSongList,
                    onSongMore = { sheetSong = it },
                    onOpenSearch = { showSearch = true },
                    onOpenSettings = { showSettings = true },
                    onScanLibrary = vm::scanLibrary
                )
                1 -> SamplesScreen(
                    allSongs = allSongs,
                    onPlaySong = { vm.playSongList(listOf(it), 0, false); showFullPlayer = true },
                    onToggleLike = vm::toggleFavorite
                )
                2 -> LibraryScreen(
                    allSongs = allSongs,
                    favoriteSongs = favoriteSongs,
                    songsWithLyrics = songsWithLyrics,
                    playlists = playlists,
                    currentSongId = playback.currentSong?.id,
                    onPlayList = vm::playSongList,
                    onCreatePlaylist = vm::createPlaylist,
                    onSongMore = { sheetSong = it },
                    onScanLibrary = vm::scanLibrary
                )
                3 -> FoldersScreen(
                    allSongs = allSongs,
                    currentSongId = playback.currentSong?.id,
                    onPlayFolder = vm::playFolderSequentially,
                    onPlayList = vm::playSongList,
                    onSongMore = { sheetSong = it }
                )
                4 -> ArtistsScreen(
                    allSongs = allSongs,
                    ratings = ratings,
                    onPlayList = vm::playSongList,
                    onRateArtist = vm::rateArtist
                )
            }
        }
    }
}
