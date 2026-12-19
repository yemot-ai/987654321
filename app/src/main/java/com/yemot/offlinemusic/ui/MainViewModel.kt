package com.yemot.offlinemusic.ui

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.yemot.offlinemusic.data.db.*
import com.yemot.offlinemusic.data.prefs.AppSettings
import com.yemot.offlinemusic.data.prefs.BackgroundMode
import com.yemot.offlinemusic.data.prefs.SettingsRepository
import com.yemot.offlinemusic.data.prefs.TranscriptionSpeedMode
import com.yemot.offlinemusic.data.scanner.MediaStoreScanner
import com.yemot.offlinemusic.data.scanner.NaturalOrderComparator
import com.yemot.offlinemusic.engine.*
import com.yemot.offlinemusic.service.MusicPlaybackService
import com.yemot.offlinemusic.service.TranscriptionForegroundService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlaybackUiState(
    val currentSong: SongEntity? = null,
    val queue: List<SongEntity> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 1L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerMinutes: Int? = null
)

data class SearchResultState(
    val query: String = "",
    val matchingSongs: List<SongEntity> = emptyList(),
    val matchingLyricLines: List<Pair<SongEntity, LyricLineEntity>> = emptyList()
)

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanner: MediaStoreScanner,
    private val songDao: SongDao,
    private val lyricsDao: LyricsDao,
    private val playlistDao: PlaylistDao,
    private val historyDao: HistoryDao,
    private val modelProvider: ModelProvider,
    private val lyricsEngine: LyricsEngine,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val allSongs: StateFlow<List<SongEntity>> = songDao.observeAllSongs()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val favoriteSongs: StateFlow<List<SongEntity>> = songDao.observeFavoriteSongs()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val recentlyAdded: StateFlow<List<SongEntity>> = songDao.observeRecentlyAdded()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val mostPlayed: StateFlow<List<SongEntity>> = songDao.observeMostPlayed()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val songsWithLyrics: StateFlow<List<SongEntity>> = songDao.observeSongsWithLyrics()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val lastPlayedSong: StateFlow<SongEntity?> = songDao.observeLastPlayedSong()
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    val playlists: StateFlow<List<PlaylistEntity>> = playlistDao.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val installedModels: StateFlow<List<InstalledModelEntity>> = modelProvider.observeModels()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val artistRatings: StateFlow<List<ArtistRatingEntity>> = historyDao.observeArtistRatings()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val engineProgress: StateFlow<EngineProgress> = lyricsEngine.progress

    private val _playback = MutableStateFlow(PlaybackUiState())
    val playback: StateFlow<PlaybackUiState> = _playback.asStateFlow()

    private val _searchState = MutableStateFlow(SearchResultState())
    val searchState: StateFlow<SearchResultState> = _searchState.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private var mediaController: MediaController? = null

    init {
        connectMediaController()
        startPositionTicker()
        viewModelScope.launch { modelProvider.scanBundledAssetModels() }
    }

    private fun connectMediaController() {
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            runCatching {
                val controller = future.get()
                mediaController = controller
                controller.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _playback.update { it.copy(isPlaying = isPlaying) }
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val id = mediaItem?.mediaId?.toLongOrNull() ?: return
                        val song = allSongs.value.firstOrNull { it.id == id }
                        _playback.update {
                            it.copy(
                                currentSong = song ?: it.currentSong,
                                durationMs = (song?.durationMs ?: controller.duration).coerceAtLeast(1L)
                            )
                        }
                        viewModelScope.launch {
                            songDao.recordPlay(id)
                            historyDao.insertHistory(ListeningHistoryEntity(songId = id))
                        }
                    }

                    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                        _playback.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
                    }

                    override fun onRepeatModeChanged(repeatMode: Int) {
                        _playback.update { it.copy(repeatMode = repeatMode) }
                    }
                })
            }
        }, MoreExecutors.directExecutor())
    }

    private fun startPositionTicker() {
        viewModelScope.launch {
            while (true) {
                delay(350)
                val ctrl = mediaController
                if (ctrl != null && ctrl.isPlaying) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.coerceAtLeast(1L)
                    _playback.update { it.copy(positionMs = pos, durationMs = dur) }
                    _playback.value.currentSong?.let { s ->
                        if (pos % 3500 < 400) {
                            songDao.updateLastPosition(s.id, pos)
                        }
                    }
                }
            }
        }
    }

    fun scanLibrary() {
        viewModelScope.launch {
            val scanned = scanner.scanDeviceAudio()
            if (scanned.isNotEmpty()) {
                songDao.insertAllIgnore(scanned)
                _toastMessage.tryEmit("נסרקו ${scanned.size} שירים מהמכשיר")
            } else {
                _toastMessage.tryEmit("לא נמצאו קובצי אודיו. ודא שהרשאת האודיו מאושרת.")
            }
        }
    }

    fun playSongList(songs: List<SongEntity>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        val ctrl = mediaController ?: run {
            _toastMessage.tryEmit("שירות הניגון עדיין נטען, נסה שוב")
            return
        }
        val items = songs.map { song ->
            MediaItem.Builder()
                .setMediaId(song.id.toString())
                .setUri(Uri.parse(song.contentUri))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist)
                        .setAlbumTitle(song.album)
                        .build()
                )
                .build()
        }
        ctrl.shuffleModeEnabled = shuffle
        ctrl.setMediaItems(items, startIndex.coerceIn(0, songs.lastIndex), 0L)
        ctrl.prepare()
        ctrl.play()

        val selected = songs[startIndex.coerceIn(0, songs.lastIndex)]
        _playback.update {
            it.copy(
                currentSong = selected,
                queue = songs,
                isPlaying = true,
                durationMs = selected.durationMs.coerceAtLeast(1L),
                shuffleEnabled = shuffle
            )
        }
    }

    fun playFolderSequentially(folderPath: String, shuffle: Boolean = false) {
        val grouped = allSongs.value.groupBy { it.folderPath }
        val sortedFolders = grouped.keys.sortedWith(NaturalOrderComparator)
        val ordered = mutableListOf<SongEntity>()
        val startFolderIdx = sortedFolders.indexOf(folderPath).coerceAtLeast(0)
        val rotatedFolders = sortedFolders.drop(startFolderIdx) + sortedFolders.take(startFolderIdx)
        for (fp in rotatedFolders) {
            val inFolder = grouped[fp].orEmpty().sortedWith(
                compareBy<SongEntity> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                    .thenComparator { a, b -> NaturalOrderComparator.compare(a.fileName, b.fileName) }
            )
            ordered.addAll(inFolder)
        }
        playSongList(ordered, 0, shuffle = shuffle)
    }

    fun togglePlayPause() {
        val ctrl = mediaController ?: return
        if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
    }

    fun seekTo(posMs: Long) {
        mediaController?.seekTo(posMs.coerceAtLeast(0L))
        _playback.update { it.copy(positionMs = posMs.coerceAtLeast(0L)) }
    }

    fun skipNext() { mediaController?.seekToNext() }
    fun skipPrevious() { mediaController?.seekToPrevious() }

    fun toggleShuffle() {
        val ctrl = mediaController ?: return
        ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val ctrl = mediaController ?: return
        ctrl.repeatMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun cyclePlaybackSpeed() {
        val ctrl = mediaController ?: return
        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val next = speeds[(speeds.indexOf(_playback.value.playbackSpeed) + 1) % speeds.size]
        ctrl.setPlaybackSpeed(next)
        _playback.update { it.copy(playbackSpeed = next) }
    }

    fun setSleepTimer(minutes: Int?) {
        _playback.update { it.copy(sleepTimerMinutes = minutes) }
        if (minutes != null) {
            _toastMessage.tryEmit("טיימר שינה הוגדר ל-$minutes דקות")
            viewModelScope.launch {
                delay(minutes * 60_000L)
                if (_playback.value.sleepTimerMinutes == minutes) {
                    mediaController?.pause()
                    _playback.update { it.copy(sleepTimerMinutes = null) }
                }
            }
        }
    }

    fun toggleFavorite(song: SongEntity) {
        viewModelScope.launch {
            songDao.setFavorite(song.id, !song.isFavorite)
            if (_playback.value.currentSong?.id == song.id) {
                _playback.update { it.copy(currentSong = song.copy(isFavorite = !song.isFavorite)) }
            }
        }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        val cleanName = name.trim()
        viewModelScope.launch {
            playlistDao.createPlaylist(PlaylistEntity(name = cleanName, accentHex = settings.value.accentColorHex))
            _toastMessage.tryEmit("הפלייליסט \"$cleanName\" נוצר")
        }
    }

    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            playlistDao.addSongToPlaylist(PlaylistSongCrossRef(playlistId, songId, 0))
            _toastMessage.tryEmit("השיר נוסף לפלייליסט")
        }
    }

    fun rateArtist(artistName: String, stars: Int, skipped: Boolean = false) {
        viewModelScope.launch {
            historyDao.upsertArtistRating(ArtistRatingEntity(artistName, stars, skipped))
        }
    }

    fun observeLyricsFor(songId: Long): Flow<List<LyricLineEntity>> = lyricsDao.observeLyricsForSong(songId)

    fun requestTranscribeSong(song: SongEntity, force: Boolean = false) {
        if (installedModels.value.isEmpty() && LyricsPostProcessor.findSidecarLyricsFile(song.filePath) == null) {
            _toastMessage.tryEmit("אין מודל ONNX מותקן. ייבא מודל בהגדרות ← ניהול מודלים.")
            return
        }
        TranscriptionForegroundService.enqueueSong(context, song.id, highPriority = true)
        _toastMessage.tryEmit("השיר \"${song.title}\" נוסף לראש תור התמלול")
    }

    fun transcribeEntireLibrary() {
        val pending = allSongs.value.filter { it.lyricsStatus == LyricsStatus.NONE.name }
        if (pending.isEmpty()) {
            _toastMessage.tryEmit("כל השירים בספרייה כבר תומללו")
            return
        }
        pending.forEach { song ->
            TranscriptionForegroundService.enqueueSong(context, song.id, highPriority = false)
        }
        _toastMessage.tryEmit("${pending.size} שירים נוספו לתור התמלול")
    }

    fun saveEditedLyrics(songId: Long, editedLines: List<LyricLineEntity>) {
        viewModelScope.launch {
            val normalized = editedLines
                .sortedBy { it.startMs }
                .mapIndexed { i, line -> line.copy(lineIndex = i, isManuallyEdited = true, confidence = 1.0f) }
            lyricsDao.replaceLyrics(songId, normalized)
            songDao.updateLyricsCompleted(songId, LyricsStatus.MANUALLY_EDITED.name, "manual", "עריכה ידנית", 1.0f)
            _toastMessage.tryEmit("המילים נשמרו ולא יידרסו בתמלול אוטומטי")
        }
    }

    fun deleteLyrics(songId: Long) {
        viewModelScope.launch {
            lyricsDao.deleteLyricsForSong(songId)
            songDao.updateLyricsProgress(songId, LyricsStatus.NONE.name, 0)
            _toastMessage.tryEmit("המילים נמחקו")
        }
    }

    fun exportLrcText(song: SongEntity, lines: List<LyricLineEntity>): String {
        return LyricsPostProcessor.exportToLrc(lines, song.title, song.artist)
    }

    fun importOnnxModel(uri: Uri, languageCode: String = "he", licenseName: String = "CC-BY-4.0 / Apache-2.0") {
        viewModelScope.launch {
            val result = modelProvider.importModelFromUri(uri, languageCode, licenseName)
            result.onSuccess {
                _toastMessage.tryEmit("המודל \"${it.displayName}\" יובא בהצלחה!")
            }.onFailure {
                _toastMessage.tryEmit(it.localizedMessage ?: "שגיאה בייבוא המודל")
            }
        }
    }

    fun deleteOnnxModel(model: InstalledModelEntity) {
        viewModelScope.launch {
            modelProvider.deleteModel(model)
            _toastMessage.tryEmit("המודל נמחק")
        }
    }

    fun runSearch(query: String) {
        _searchState.update { it.copy(query = query) }
        if (query.isBlank()) {
            _searchState.value = SearchResultState()
            return
        }
        viewModelScope.launch {
            val metaSongs = songDao.searchMetadata(query.trim())
            val ftsSafe = query.trim().replace("\"", "") + "*"
            val lyricMatches = runCatching { lyricsDao.searchInsideLyrics(ftsSafe) }.getOrDefault(emptyList())
            val songMap = allSongs.value.associateBy { it.id }
            val pairs = lyricMatches.mapNotNull { line -> songMap[line.songId]?.let { it to line } }
            _searchState.value = SearchResultState(query, metaSongs, pairs)
        }
    }

    fun setAccentColor(hex: Long) = viewModelScope.launch { settingsRepository.setAccentColor(hex) }
    fun setBackgroundMode(mode: BackgroundMode) = viewModelScope.launch { settingsRepository.setBackgroundMode(mode) }
    fun setDynamicCoverColor(enabled: Boolean) = viewModelScope.launch { settingsRepository.setDynamicCoverColor(enabled) }
    fun setHaptics(enabled: Boolean) = viewModelScope.launch { settingsRepository.setHapticsEnabled(enabled) }
    fun adjustLyricsFont(delta: Float) = viewModelScope.launch {
        settingsRepository.setLyricsFontSize(settings.value.lyricsFontSizeSp + delta)
    }
    fun setAutoTranscribe(enabled: Boolean) = viewModelScope.launch { settingsRepository.setAutoTranscribe(enabled) }
    fun setChargingOnly(enabled: Boolean) = viewModelScope.launch { settingsRepository.setChargingOnly(enabled) }
    fun setSpeedMode(mode: TranscriptionSpeedMode) = viewModelScope.launch { settingsRepository.setSpeedMode(mode) }
    fun setVocalSeparation(enabled: Boolean) = viewModelScope.launch { settingsRepository.setVocalSeparation(enabled) }

    override fun onCleared() {
        mediaController?.release()
        super.onCleared()
    }
}
