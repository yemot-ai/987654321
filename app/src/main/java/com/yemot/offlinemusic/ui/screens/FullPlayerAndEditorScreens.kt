package com.yemot.offlinemusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.yemot.offlinemusic.data.db.LyricLineEntity
import com.yemot.offlinemusic.data.db.SongEntity
import com.yemot.offlinemusic.engine.EngineProgress
import com.yemot.offlinemusic.ui.PlaybackUiState
import com.yemot.offlinemusic.ui.components.*
import com.yemot.offlinemusic.ui.theme.LocalMusicColors

@Composable
fun FullPlayerScreen(
    playback: PlaybackUiState,
    lyrics: List<LyricLineEntity>,
    lyricsFontSizeSp: Float,
    engineProgress: EngineProgress,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onSleepTimer: (Int?) -> Unit,
    onTranscribe: (SongEntity) -> Unit,
    onOpenEditor: (SongEntity) -> Unit,
    onAdjustLyricsFont: (Float) -> Unit,
    onSelectQueueIndex: (Int) -> Unit
) {
    val colors = LocalMusicColors.current
    val song = playback.currentSong ?: return
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Now Playing, 1 = Lyrics, 2 = Up Next
    val tabs = listOf("עכשיו מנגן", "מילים", "הבאים בתור")
    var showSleepDialog by remember { mutableStateOf(false) }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            containerColor = colors.surfaceCard,
            title = { Text("טיימר שינה", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45, 60).forEach { mins ->
                        TextButton(onClick = { onSleepTimer(mins); showSleepDialog = false }) {
                            Text("$mins דקות", color = colors.accent, fontSize = 16.sp)
                        }
                    }
                    TextButton(onClick = { onSleepTimer(null); showSleepDialog = false }) {
                        Text("בטל טיימר", color = colors.textSecondary)
                    }
                }
            },
            confirmButton = {}
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        // Top dismiss bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "סגור", tint = colors.textPrimary, modifier = Modifier.size(30.dp))
            }
            Text(
                text = song.album,
                color = colors.textSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onOpenEditor(song) }) {
                Icon(Icons.Default.Edit, contentDescription = "ערוך מילים", tint = colors.textSecondary)
            }
        }

        // Main Content Area based on active tab
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        SongArtwork(albumId = song.albumId, size = 280.dp, cornerRadius = 24.dp)

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(song.title, color = colors.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(song.artist, color = colors.textSecondary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                HeartLikeButton(isLiked = song.isFavorite, onToggle = { onToggleLike(song) })
                            }
                            Spacer(Modifier.height(12.dp))
                            Slider(
                                value = playback.positionMs.toFloat().coerceIn(0f, playback.durationMs.toFloat()),
                                onValueChange = { onSeek(it.toLong()) },
                                valueRange = 0f..playback.durationMs.toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.accent,
                                    activeTrackColor = colors.accent,
                                    inactiveTrackColor = colors.surfaceElevated
                                )
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatDuration(playback.positionMs), color = colors.textSecondary, fontSize = 12.sp)
                                Text(formatDuration(playback.durationMs), color = colors.textSecondary, fontSize = 12.sp)
                            }
                        }

                        // Primary Transport Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onToggleShuffle) {
                                Icon(Icons.Default.Shuffle, contentDescription = "ערבב", tint = if (playback.shuffleEnabled) colors.accent else colors.textSecondary)
                            }
                            IconButton(onClick = onPrev) {
                                Icon(Icons.Default.SkipPrevious, contentDescription = "הקודם", tint = colors.textPrimary, modifier = Modifier.size(34.dp))
                            }
                            AccentPlayButton(isPlaying = playback.isPlaying, onClick = onTogglePlay, size = 64.dp)
                            IconButton(onClick = onNext) {
                                Icon(Icons.Default.SkipNext, contentDescription = "הבא", tint = colors.textPrimary, modifier = Modifier.size(34.dp))
                            }
                            IconButton(onClick = onCycleRepeat) {
                                val icon = if (playback.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat
                                Icon(icon, contentDescription = "חזרה", tint = if (playback.repeatMode != Player.REPEAT_MODE_OFF) colors.accent else colors.textSecondary)
                            }
                        }

                        // Secondary Controls Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onCycleSpeed) {
                                Text("${playback.playbackSpeed}x", color = colors.textSecondary, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = { showSleepDialog = true }) {
                                Icon(
                                    Icons.Default.Bedtime,
                                    contentDescription = "טיימר שינה",
                                    tint = if (playback.sleepTimerMinutes != null) colors.accent else colors.textSecondary
                                )
                            }
                            IconButton(onClick = { selectedTab = 1 }) {
                                Icon(Icons.Default.Lyrics, contentDescription = "מילים", tint = colors.accent)
                            }
                        }
                    }
                }

                1 -> {
                    SyncedLyricsTab(
                        song = song,
                        lyrics = lyrics,
                        positionMs = playback.positionMs,
                        fontSizeSp = lyricsFontSizeSp,
                        engineProgress = engineProgress,
                        onSeek = onSeek,
                        onTranscribe = { onTranscribe(song) },
                        onOpenEditor = { onOpenEditor(song) },
                        onAdjustFont = onAdjustLyricsFont
                    )
                }

                2 -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(playback.queue) { idx, qSong ->
                            SongRowItem(
                                song = qSong,
                                isCurrent = qSong.id == song.id,
                                onClick = { onSelectQueueIndex(idx) },
                                onMoreClick = {}
                            )
                        }
                    }
                }
            }
        }

        // Bottom 3-Tab Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            tabs.forEachIndexed { idx, label ->
                val active = selectedTab == idx
                Surface(
                    color = if (active) colors.accent.copy(alpha = 0.18f) else Color.Transparent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.clickable { selectedTab = idx }
                ) {
                    Text(
                        text = label,
                        color = if (active) colors.accent else colors.textSecondary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncedLyricsTab(
    song: SongEntity,
    lyrics: List<LyricLineEntity>,
    positionMs: Long,
    fontSizeSp: Float,
    engineProgress: EngineProgress,
    onSeek: (Long) -> Unit,
    onTranscribe: () -> Unit,
    onOpenEditor: () -> Unit,
    onAdjustFont: (Float) -> Unit
) {
    val colors = LocalMusicColors.current
    val listState = rememberLazyListState()

    val activeIndex = remember(lyrics, positionMs) {
        lyrics.indexOfLast { positionMs >= it.startMs }.coerceAtLeast(0)
    }

    LaunchedEffect(activeIndex) {
        if (lyrics.isNotEmpty() && activeIndex in lyrics.indices) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (lyrics.any { it.isManuallyEdited }) "נערך ידנית" else "תמלול אוטומטי אופליין",
                color = colors.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onAdjustFont(-2f) }) {
                Icon(Icons.Default.TextDecrease, contentDescription = "הקטן גופן", tint = colors.textSecondary)
            }
            IconButton(onClick = { onAdjustFont(2f) }) {
                Icon(Icons.Default.TextIncrease, contentDescription = "הגדל גופן", tint = colors.textSecondary)
            }
            IconButton(onClick = onOpenEditor) {
                Icon(Icons.Default.EditNote, contentDescription = "ערוך", tint = colors.accent)
            }
        }

        if (engineProgress.isRunning && engineProgress.activeSongId == song.id) {
            Surface(color = colors.surfaceCard, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("${engineProgress.stageName} (${engineProgress.percent}%)", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { engineProgress.percent / 100f },
                        color = colors.accent,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (lyrics.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Lyrics, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text("אין עדיין מילים לשיר זה", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("התמלול מתבצע 100% באופליין על המכשיר בלי לעצור את הניגון", color = colors.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                AccentPillButton("תמלל את השיר", Icons.Default.AutoAwesome, onClick = onTranscribe)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 24.dp)
            ) {
                itemsIndexed(lyrics) { idx, line ->
                    val isCurrent = idx == activeIndex
                    val lowConf = line.confidence < 0.55f
                    Text(
                        text = line.text,
                        color = when {
                            isCurrent -> colors.accent
                            lowConf -> Color(0xFFFFB300).copy(alpha = 0.65f)
                            else -> colors.textPrimary.copy(alpha = 0.45f)
                        },
                        fontSize = if (isCurrent) (fontSizeSp + 3f).sp else fontSizeSp.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        lineHeight = (fontSizeSp + 10f).sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSeek(line.startMs) }
                            .padding(vertical = 4.dp, horizontal = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LyricsEditorScreen(
    song: SongEntity,
    initialLines: List<LyricLineEntity>,
    onSave: (List<LyricLineEntity>) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalMusicColors.current
    var lines by remember(initialLines) { mutableStateOf(initialLines) }
    val undoStack = remember { mutableStateListOf<List<LyricLineEntity>>() }
    val redoStack = remember { mutableStateListOf<List<LyricLineEntity>>() }

    fun applyChange(newList: List<LyricLineEntity>) {
        undoStack.add(lines)
        redoStack.clear()
        lines = newList
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "סגור", tint = colors.textPrimary)
                }
                Text("עורך מילים: ${song.title}", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(
                    enabled = undoStack.isNotEmpty(),
                    onClick = {
                        redoStack.add(lines)
                        lines = undoStack.removeAt(undoStack.lastIndex)
                    }
                ) { Icon(Icons.Default.Undo, contentDescription = "בטל", tint = if (undoStack.isNotEmpty()) colors.textPrimary else colors.textSecondary.copy(0.35f)) }
                IconButton(
                    enabled = redoStack.isNotEmpty(),
                    onClick = {
                        undoStack.add(lines)
                        lines = redoStack.removeAt(redoStack.lastIndex)
                    }
                ) { Icon(Icons.Default.Redo, contentDescription = "חזור", tint = if (redoStack.isNotEmpty()) colors.textPrimary else colors.textSecondary.copy(0.35f)) }
                TextButton(onClick = { onSave(lines); onClose() }) {
                    Text("שמור", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val nextMs = (lines.lastOrNull()?.endMs ?: 0L) + 2000L
                    applyChange(
                        lines + LyricLineEntity(
                            songId = song.id,
                            lineIndex = lines.size,
                            startMs = nextMs,
                            endMs = nextMs + 3000L,
                            text = "",
                            isManuallyEdited = true
                        )
                    )
                },
                containerColor = colors.accent,
                contentColor = colors.onAccent
            ) {
                Icon(Icons.Default.Add, contentDescription = "הוסף שורה")
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 90.dp)
        ) {
            itemsIndexed(lines) { idx, line ->
                Surface(color = colors.surfaceCard, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(formatDuration(line.startMs), color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = {
                                val updated = lines.toMutableList()
                                updated[idx] = line.copy(startMs = (line.startMs - 500L).coerceAtLeast(0L))
                                applyChange(updated)
                            }) { Text("-0.5s", color = colors.textSecondary) }
                            TextButton(onClick = {
                                val updated = lines.toMutableList()
                                updated[idx] = line.copy(startMs = line.startMs + 500L)
                                applyChange(updated)
                            }) { Text("+0.5s", color = colors.textSecondary) }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = {
                                val updated = lines.toMutableList().apply { removeAt(idx) }
                                applyChange(updated)
                            }) { Icon(Icons.Default.DeleteOutline, contentDescription = "מחק שורה", tint = colors.textSecondary) }
                        }
                        OutlinedTextField(
                            value = line.text,
                            onValueChange = { newText ->
                                val updated = lines.toMutableList()
                                updated[idx] = line.copy(text = newText)
                                lines = updated
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("הקלד שורת שיר...") }
                        )
                    }
                }
            }
        }
    }
}
