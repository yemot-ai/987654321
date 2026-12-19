package com.yemot.offlinemusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yemot.offlinemusic.data.db.InstalledModelEntity
import com.yemot.offlinemusic.data.db.SongEntity
import com.yemot.offlinemusic.data.prefs.AppSettings
import com.yemot.offlinemusic.data.prefs.BackgroundMode
import com.yemot.offlinemusic.data.prefs.TranscriptionSpeedMode
import com.yemot.offlinemusic.ui.SearchResultState
import com.yemot.offlinemusic.ui.components.AccentPillButton
import com.yemot.offlinemusic.ui.components.SongRowItem
import com.yemot.offlinemusic.ui.components.formatDuration
import com.yemot.offlinemusic.ui.theme.AccentPresets
import com.yemot.offlinemusic.ui.theme.LocalMusicColors

@Composable
fun SearchScreen(
    searchState: SearchResultState,
    currentSongId: Long?,
    onQueryChange: (String) -> Unit,
    onPlaySong: (SongEntity, Long) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalMusicColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.ArrowForward, contentDescription = "חזור", tint = colors.textPrimary)
            }
            OutlinedTextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                placeholder = { Text("חפש שיר, זמר, תיקייה או מילים...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            if (searchState.matchingSongs.isNotEmpty()) {
                item {
                    Text("שירים ואמנים", color = colors.accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp, 8.dp))
                }
                items(searchState.matchingSongs) { song ->
                    SongRowItem(song, song.id == currentSongId, { onPlaySong(song, 0L) }, {})
                }
            }
            if (searchState.matchingLyricLines.isNotEmpty()) {
                item {
                    Text("תוצאות בתוך מילות שירים (FTS)", color = colors.accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp, 12.dp))
                }
                items(searchState.matchingLyricLines) { (song, line) ->
                    Surface(
                        color = colors.surfaceCard,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clickable { onPlaySong(song, line.startMs) }
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("${song.title} • ${formatDuration(line.startMs)}", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(line.text, color = colors.textPrimary, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsAndModelsScreen(
    settings: AppSettings,
    installedModels: List<InstalledModelEntity>,
    onSelectAccent: (Long) -> Unit,
    onSelectBgMode: (BackgroundMode) -> Unit,
    onToggleDynamicCover: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleAutoTranscribe: (Boolean) -> Unit,
    onToggleChargingOnly: (Boolean) -> Unit,
    onSelectSpeedMode: (TranscriptionSpeedMode) -> Unit,
    onImportModelClick: () -> Unit,
    onDeleteModel: (InstalledModelEntity) -> Unit,
    onTranscribeAll: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalMusicColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.ArrowForward, contentDescription = "חזור", tint = colors.textPrimary)
                }
                Text("הגדרות ועיצוב", color = colors.textPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Live Preview Card (Section 3.2)
        item {
            Surface(color = colors.surfaceCard, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("תצוגה מקדימה חיה", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(colors.accent),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.PlayArrow, contentDescription = null, tint = colors.onAccent) }
                        Column(Modifier.weight(1f)) {
                            Text("שיר לדוגמה", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                            Text("הצבע מתעדכן מיידית בכל האפליקציה", color = colors.textSecondary, fontSize = 12.sp)
                        }
                        Surface(color = colors.accent, shape = RoundedCornerShape(14.dp)) {
                            Text("פעיל", color = colors.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }

                    // Circular Accent Color Picker
                    Text("צבע הדגשה", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(AccentPresets) { preset ->
                            val selected = settings.accentColorHex == preset.hex
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.hex))
                                    .then(
                                        if (selected) Modifier.border(3.dp, colors.textPrimary, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { onSelectAccent(preset.hex) }
                            )
                        }
                    }

                    // Background Mode Selector
                    Text("רקע", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val modes = listOf(
                            BackgroundMode.DARK to "כהה",
                            BackgroundMode.AMOLED to "AMOLED",
                            BackgroundMode.LIGHT to "בהיר",
                            BackgroundMode.SYSTEM to "מערכת"
                        )
                        modes.forEach { (mode, label) ->
                            val active = settings.backgroundMode == mode
                            Surface(
                                color = if (active) colors.accent else colors.surfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.clickable { onSelectBgMode(mode) }
                            ) {
                                Text(
                                    label,
                                    color = if (active) colors.onAccent else colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    SettingsSwitchRow("צבע דינמי מעטיפת האלבום", settings.dynamicCoverColor, onToggleDynamicCover)
                    SettingsSwitchRow("רטט עדין בלחיצות", settings.hapticsEnabled, onToggleHaptics)
                }
            }
        }

        // Model Manager (Section 2.3)
        item {
            Surface(color = colors.surfaceCard, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ניהול מודלי תמלול (ONNX אופליין)", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "האפליקציה פועלת ללא אינטרנט. ניתן לייבא מודל עברית (כגון ivrit-ai Whisper ONNX) או מודל רב-לשוני מקובץ בזיכרון המכשיר.",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                    AccentPillButton("ייבא מודל .onnx מהמכשיר", Icons.Default.UploadFile, onClick = onImportModelClick, modifier = Modifier.fillMaxWidth())

                    if (installedModels.isEmpty()) {
                        Text("אין מודלים מותקנים כרגע.", color = colors.textSecondary, fontSize = 13.sp)
                    } else {
                        installedModels.forEach { model ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceElevated)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(model.displayName, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                    val sizeMb = "%.1f MB".format(model.sizeBytes / (1024f * 1024f))
                                    Text("שפה: ${model.languageCode} • $sizeMb • ${model.licenseName}", color = colors.textSecondary, fontSize = 12.sp)
                                }
                                IconButton(onClick = { onDeleteModel(model) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "מחק מודל", tint = colors.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Transcription Settings
        item {
            Surface(color = colors.surfaceCard, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("הגדרות תמלול ותור", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    SettingsSwitchRow("תמלול אוטומטי לשירים חדשים", settings.autoTranscribeNewSongs, onToggleAutoTranscribe)
                    SettingsSwitchRow("תמלל רק כשהמכשיר בטעינה", settings.transcribeChargingOnly, onToggleChargingOnly)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            TranscriptionSpeedMode.FAST to "מהיר",
                            TranscriptionSpeedMode.BALANCED to "מאוזן",
                            TranscriptionSpeedMode.ACCURATE to "מדויק"
                        ).forEach { (mode, label) ->
                            val active = settings.speedMode == mode
                            Surface(
                                color = if (active) colors.accent else colors.surfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.clickable { onSelectSpeedMode(mode) }
                            ) {
                                Text(label, color = if (active) colors.onAccent else colors.textPrimary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                            }
                        }
                    }
                    OutlinedButton(onClick = onTranscribeAll, modifier = Modifier.fillMaxWidth()) {
                        Text("תמלל את כל הספרייה", color = colors.accent)
                    }
                }
            }
        }

        // About & Open Source Licenses
        item {
            Surface(color = colors.surfaceCard, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("אודות ורישיונות קוד פתוח", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("• אופליין 100% — ללא הרשאת INTERNET", color = colors.textPrimary, fontSize = 13.sp)
                    Text("• AndroidX Media3 (ExoPlayer) — Apache 2.0", color = colors.textSecondary, fontSize = 12.sp)
                    Text("• ONNX Runtime Mobile — MIT License", color = colors.textSecondary, fontSize = 12.sp)
                    Text("• Jetpack Compose, Room, Hilt, Glance — Apache 2.0", color = colors.textSecondary, fontSize = 12.sp)
                    Text("• Coil Image Loader — Apache 2.0", color = colors.textSecondary, fontSize = 12.sp)
                    Text("• תמיכה במודלי קהילה עבריים פתוחים (כגון ivrit-ai — CC-BY-4.0)", color = colors.textSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = LocalMusicColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = colors.textPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
        )
    }
}
