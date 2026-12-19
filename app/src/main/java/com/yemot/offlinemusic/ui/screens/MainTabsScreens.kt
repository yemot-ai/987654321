package com.yemot.offlinemusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yemot.offlinemusic.data.db.ArtistRatingEntity
import com.yemot.offlinemusic.data.db.PlaylistEntity
import com.yemot.offlinemusic.data.db.SongEntity
import com.yemot.offlinemusic.data.scanner.NaturalOrderComparator
import com.yemot.offlinemusic.ui.components.*
import com.yemot.offlinemusic.ui.theme.LocalMusicColors

private val MOOD_CHIPS = listOf("רגוע", "קצבי", "שמח", "מרגש", "אימון", "שקיעה", "לימוד")

@Composable
fun HomeScreen(
    allSongs: List<SongEntity>,
    recentlyAdded: List<SongEntity>,
    mostPlayed: List<SongEntity>,
    songsWithLyrics: List<SongEntity>,
    lastPlayed: SongEntity?,
    currentSongId: Long?,
    modelsCount: Int,
    onPlayList: (List<SongEntity>, Int, Boolean) -> Unit,
    onSongMore: (SongEntity) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onScanLibrary: () -> Unit
) {
    val colors = LocalMusicColors.current
    var selectedMood by remember { mutableStateOf<String?>(null) }
    var dismissResumeCard by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.accentGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "נגן מילים",
                    color = colors.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenSearch) {
                    Icon(Icons.Default.Search, contentDescription = "חיפוש", tint = colors.textPrimary)
                }
                IconButton(onClick = onScanLibrary) {
                    Icon(Icons.Default.Refresh, contentDescription = "סרוק שירים", tint = colors.textSecondary)
                }
                BadgedBox(
                    badge = {
                        if (modelsCount == 0) {
                            Badge(containerColor = colors.accent) { Text("!", color = colors.onAccent) }
                        }
                    }
                ) {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "הגדרות", tint = colors.textPrimary)
                    }
                }
            }
        }

        // Mood Chips Row
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(MOOD_CHIPS) { mood ->
                    val active = selectedMood == mood
                    Surface(
                        color = if (active) colors.accent else colors.surfaceCard,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .clickable {
                                selectedMood = if (active) null else mood
                                if (!active && allSongs.isNotEmpty()) {
                                    onPlayList(allSongs.shuffled(), 0, true)
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mood,
                                color = if (active) colors.onAccent else colors.textPrimary,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Continue where you left off card
        if (lastPlayed != null && !dismissResumeCard) {
            item {
                Surface(
                    color = colors.surfaceCard,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SongArtwork(albumId = lastPlayed.albumId, size = 56.dp, cornerRadius = 12.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("המשך מאיפה שעצרת", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(lastPlayed.title, color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${lastPlayed.artist} • ${formatDuration(lastPlayed.lastPositionMs)}", color = colors.textSecondary, fontSize = 13.sp)
                        }
                        AccentPlayButton(
                            isPlaying = false,
                            onClick = { onPlayList(listOf(lastPlayed), 0, false) },
                            size = 44.dp
                        )
                        IconButton(onClick = { dismissResumeCard = true }) {
                            Icon(Icons.Default.Close, contentDescription = "הסר", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        if (allSongs.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = colors.accent, modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("הספרייה ריקה כרגע", color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("סרוק את קובצי האודיו מהמכשיר באופליין מלא", color = colors.textSecondary, fontSize = 14.sp)
                    Spacer(Modifier.height(16.dp))
                    AccentPillButton("סרוק מוזיקה במכשיר", Icons.Default.Search, onClick = onScanLibrary)
                }
            }
        } else {
            item {
                HorizontalSongSection(
                    title = "נוספו לאחרונה",
                    songs = recentlyAdded,
                    onPlay = { idx -> onPlayList(recentlyAdded, idx, false) },
                    onMore = onSongMore
                )
            }
            if (mostPlayed.isNotEmpty()) {
                item {
                    HorizontalSongSection(
                        title = "הכי מושמעים",
                        songs = mostPlayed,
                        onPlay = { idx -> onPlayList(mostPlayed, idx, false) },
                        onMore = onSongMore
                    )
                }
            }
            if (songsWithLyrics.isNotEmpty()) {
                item {
                    HorizontalSongSection(
                        title = "שירים עם מילים",
                        songs = songsWithLyrics,
                        onPlay = { idx -> onPlayList(songsWithLyrics, idx, false) },
                        onMore = onSongMore
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizontalSongSection(
    title: String,
    songs: List<SongEntity>,
    onPlay: (Int) -> Unit,
    onMore: (SongEntity) -> Unit
) {
    val colors = LocalMusicColors.current
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("הכל", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(songs) { idx, song ->
                Column(
                    modifier = Modifier
                        .width(136.dp)
                        .clickable { onPlay(idx) }
                ) {
                    SongArtwork(albumId = song.albumId, size = 136.dp, cornerRadius = 16.dp)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(song.title, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(song.artist, color = colors.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onMore(song) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.MoreVert, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SamplesScreen(
    allSongs: List<SongEntity>,
    onPlaySong: (SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit
) {
    val colors = LocalMusicColors.current
    val sampleSongs = remember(allSongs) { allSongs.shuffled().take(25) }
    if (sampleSongs.isEmpty()) {
        Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
            Text("אין שירים לטעימות עדיין", color = colors.textSecondary)
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { sampleSongs.size })
    VerticalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) { page ->
        val song = sampleSongs[page]
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SongArtwork(albumId = song.albumId, size = 260.dp, cornerRadius = 24.dp)
                Spacer(Modifier.height(24.dp))
                Text(song.title, color = colors.textPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, color = colors.textSecondary, fontSize = 16.sp)
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    HeartLikeButton(isLiked = song.isFavorite, onToggle = { onToggleLike(song) })
                    AccentPillButton("נגן את השיר", Icons.Default.PlayArrow, onClick = { onPlaySong(song) })
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(
    allSongs: List<SongEntity>,
    favoriteSongs: List<SongEntity>,
    songsWithLyrics: List<SongEntity>,
    playlists: List<PlaylistEntity>,
    currentSongId: Long?,
    onPlayList: (List<SongEntity>, Int, Boolean) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onSongMore: (SongEntity) -> Unit,
    onScanLibrary: () -> Unit
) {
    val colors = LocalMusicColors.current
    var selectedSubTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    val subTabs = listOf("שירים", "אלבומים", "פלייליסטים", "מילים")

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = colors.surfaceCard,
            title = { Text("פלייליסט חדש", color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("שם הפלייליסט") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreatePlaylist(newPlaylistName)
                    newPlaylistName = ""
                    showCreateDialog = false
                }) { Text("צור", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("ביטול", color = colors.textSecondary) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("הספרייה שלי", color = colors.textPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                AccentPillButton(
                    text = "+ פלייליסט חדש",
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))

                // Liked Songs Gradient Card
                Surface(
                    color = colors.surfaceCard,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { if (favoriteSongs.isNotEmpty()) onPlayList(favoriteSongs, 0, false) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.accentGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.ThumbUp, contentDescription = null, tint = colors.onAccent)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("השירים שאהבתי", color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("${favoriteSongs.size} שירים", color = colors.textSecondary, fontSize = 13.sp)
                        }
                        AccentPlayButton(
                            isPlaying = false,
                            onClick = { if (favoriteSongs.isNotEmpty()) onPlayList(favoriteSongs, 0, false) },
                            size = 44.dp
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                // Internal sub-tabs
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    subTabs.forEachIndexed { index, label ->
                        val active = selectedSubTab == index
                        Surface(
                            color = if (active) colors.accent else colors.surfaceCard,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .clickable { selectedSubTab = index }
                        ) {
                            Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    label,
                                    color = if (active) colors.onAccent else colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        when (selectedSubTab) {
            0 -> itemsIndexed(allSongs, key = { _, s -> s.id }) { idx, song ->
                SongRowItem(song, song.id == currentSongId, { onPlayList(allSongs, idx, false) }, { onSongMore(song) })
            }
            1 -> {
                val albums = allSongs.groupBy { it.album }.toList()
                items(albums) { (albumName, albumSongs) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayList(albumSongs, 0, false) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SongArtwork(albumId = albumSongs.first().albumId, size = 54.dp, cornerRadius = 12.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(albumName, color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("${albumSongs.size} שירים • ${albumSongs.first().artist}", color = colors.textSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
            2 -> items(playlists) { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(pl.accentHex).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.QueueMusic, contentDescription = null, tint = Color(pl.accentHex))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(pl.name, color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            3 -> itemsIndexed(songsWithLyrics, key = { _, s -> s.id }) { idx, song ->
                SongRowItem(song, song.id == currentSongId, { onPlayList(songsWithLyrics, idx, false) }, { onSongMore(song) })
            }
        }

        item {
            Spacer(Modifier.height(16.dp))
            Surface(
                color = colors.surfaceCard,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable(onClick = onScanLibrary)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = colors.accent)
                    Spacer(Modifier.width(12.dp))
                    Text("סרוק מחדש תיקיות אודיו במכשיר", color = colors.textPrimary, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun FoldersScreen(
    allSongs: List<SongEntity>,
    currentSongId: Long?,
    onPlayFolder: (String, Boolean) -> Unit,
    onPlayList: (List<SongEntity>, Int, Boolean) -> Unit,
    onSongMore: (SongEntity) -> Unit
) {
    val colors = LocalMusicColors.current
    val folders = remember(allSongs) {
        allSongs.groupBy { it.folderPath }
            .entries
            .sortedWith { a, b -> NaturalOrderComparator.compare(a.key, b.key) }
    }
    var selectedFolderPath by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedFolderPath != null) {
                    IconButton(onClick = { selectedFolderPath = null }) {
                        Icon(Icons.Default.ArrowForward, contentDescription = "חזור", tint = colors.textPrimary)
                    }
                }
                Text(
                    text = selectedFolderPath?.substringAfterLast("/") ?: "תיקיות (${folders.size})",
                    color = colors.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (selectedFolderPath == null) {
            items(folders) { (path, songs) ->
                Surface(
                    color = colors.surfaceCard,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp)
                        .clickable { selectedFolderPath = path }
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = colors.accent, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(songs.first().folderName, color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("${songs.size} שירים", color = colors.textSecondary, fontSize = 13.sp)
                        }
                        IconButton(onClick = { onPlayFolder(path, false) }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "נגן הכל", tint = colors.accent)
                        }
                    }
                }
            }
        } else {
            val folderSongs = allSongs.filter { it.folderPath == selectedFolderPath }.sortedWith(
                compareBy<SongEntity> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                    .thenComparator { a, b -> NaturalOrderComparator.compare(a.fileName, b.fileName) }
            )
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccentPillButton("נגן הכל לפי סדר", Icons.Default.PlayArrow, { onPlayFolder(selectedFolderPath!!, false) }, Modifier.weight(1f))
                    OutlinedButton(
                        onClick = { onPlayFolder(selectedFolderPath!!, true) },
                        shape = CircleShape,
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Default.Shuffle, contentDescription = null, tint = colors.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("ערבב", color = colors.textPrimary)
                    }
                }
            }
            itemsIndexed(folderSongs) { idx, song ->
                SongRowItem(song, song.id == currentSongId, { onPlayList(folderSongs, idx, false) }, { onSongMore(song) })
            }
        }
    }
}

@Composable
fun ArtistsScreen(
    allSongs: List<SongEntity>,
    ratings: List<ArtistRatingEntity>,
    onPlayList: (List<SongEntity>, Int, Boolean) -> Unit,
    onRateArtist: (String, Int, Boolean) -> Unit
) {
    val colors = LocalMusicColors.current
    val artistsMap = remember(allSongs) { allSongs.groupBy { it.artist } }
    val ratedNames = remember(ratings) { ratings.map { it.artistName }.toSet() }
    val unratedArtist = remember(artistsMap, ratedNames) {
        artistsMap.keys.firstOrNull { !ratedNames.contains(it) && it != "אמן לא ידוע" }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        item {
            Column(Modifier.padding(16.dp)) {
                Text("זמרים", color = colors.textPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("${artistsMap.size} זמרים בספרייה", color = colors.textSecondary, fontSize = 14.sp)
            }
        }

        if (unratedArtist != null) {
            item {
                Surface(
                    color = colors.surfaceCard,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("מחכה לדירוג שלך", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(unratedArtist, color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StarRatingBar(rating = 0, onRate = { stars -> onRateArtist(unratedArtist, stars, false) })
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { onRateArtist(unratedArtist, 0, true) }) {
                                Text("דלג", color = colors.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        items(artistsMap.entries.toList()) { (artist, songs) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlayList(songs, 0, false) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = colors.accent)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(artist, color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("${songs.size} שירים", color = colors.textSecondary, fontSize = 13.sp)
                }
                IconButton(onClick = { onPlayList(songs, 0, true) }) {
                    Icon(Icons.Default.Shuffle, contentDescription = "ערבב", tint = colors.textSecondary)
                }
            }
        }
    }
}
