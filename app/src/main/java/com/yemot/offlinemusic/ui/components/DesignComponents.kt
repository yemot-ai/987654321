package com.yemot.offlinemusic.ui.components

import android.content.ContentUris
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.yemot.offlinemusic.data.db.LyricsStatus
import com.yemot.offlinemusic.data.db.SongEntity
import com.yemot.offlinemusic.ui.theme.LocalMusicColors

fun albumArtUri(albumId: Long): Uri {
    return ContentUris.withAppendedId(
        Uri.parse("content://media/external/audio/albumart"),
        albumId
    )
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}

@Composable
fun SongArtwork(
    albumId: Long,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val colors = LocalMusicColors.current
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(colors.surfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = null,
            tint = colors.accent.copy(alpha = 0.6f),
            modifier = Modifier.size(size * 0.45f)
        )
        AsyncImage(
            model = albumArtUri(albumId),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun AccentPlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    size: Dp = 56.dp,
    hapticsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = LocalMusicColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 400f),
        label = "playScale"
    )

    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(if (pressed) colors.accentPressed else colors.accent)
            .clickable(interactionSource = interactionSource, indication = null) {
                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(targetState = isPlaying, label = "playPauseMorph") { playing ->
            Icon(
                imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (playing) "השהה" else "נגן",
                tint = colors.onAccent,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

@Composable
fun AccentPillButton(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMusicColors.current
    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent
        ),
        modifier = modifier.height(52.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun HeartLikeButton(
    isLiked: Boolean,
    onToggle: () -> Unit,
    hapticsEnabled: Boolean = true
) {
    val colors = LocalMusicColors.current
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (isLiked) 1.18f else 1.0f,
        animationSpec = tween(180),
        label = "heartScale"
    )

    IconButton(onClick = {
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onToggle()
    }) {
        Icon(
            imageVector = if (isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = "אהבתי",
            tint = if (isLiked) colors.accent else colors.textSecondary,
            modifier = Modifier.scale(scale)
        )
    }
}

@Composable
fun LyricsStatusBadge(statusName: String, progress: Int) {
    val colors = LocalMusicColors.current
    val status = runCatching { LyricsStatus.valueOf(statusName) }.getOrDefault(LyricsStatus.NONE)
    val (label, tint) = when (status) {
        LyricsStatus.NONE -> return
        LyricsStatus.QUEUED -> "בתור" to colors.textSecondary
        LyricsStatus.TRANSCRIBING -> "מתמלל $progress%" to colors.accent
        LyricsStatus.READY -> "יש מילים" to colors.accent
        LyricsStatus.MANUALLY_EDITED -> "נערך ידנית" to Color(0xFF4CAF50)
        LyricsStatus.LOW_CONFIDENCE -> "ביטחון נמוך" to Color(0xFFFFB300)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SongRowItem(
    song: SongEntity,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val colors = LocalMusicColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongArtwork(albumId = song.albumId, size = 52.dp, cornerRadius = 12.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isCurrent) colors.accent else colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${song.artist} • ${formatDuration(song.durationMs)}",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                LyricsStatusBadge(song.lyricsStatus, song.lyricsProgress)
            }
        }
        IconButton(onClick = onMoreClick) {
            Icon(Icons.Default.MoreVert, contentDescription = "אפשרויות", tint = colors.textSecondary)
        }
    }
}

@Composable
fun MiniPlayerBar(
    song: SongEntity,
    isPlaying: Boolean,
    progressFraction: Float,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onToggleLike: () -> Unit
) {
    val colors = LocalMusicColors.current
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceElevated)
            .pointerInput(song.id) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -18f) onExpand()
                }
            }
            .pointerInput(song.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragAccumulator > 60f) onNext()
                        else if (dragAccumulator < -60f) onPrev()
                        dragAccumulator = 0f
                    },
                    onHorizontalDrag = { _, amount -> dragAccumulator += amount }
                )
            }
            .clickable(onClick = onExpand)
    ) {
        LinearProgressIndicator(
            progress = { progressFraction.coerceIn(0f, 1f) },
            color = colors.accent,
            trackColor = colors.textSecondary.copy(alpha = 0.2f),
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SongArtwork(albumId = song.albumId, size = 48.dp, cornerRadius = 10.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HeartLikeButton(isLiked = song.isFavorite, onToggle = onToggleLike)
            IconButton(onClick = onTogglePlay) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "נגן/השהה",
                    tint = colors.accent,
                    modifier = Modifier.size(30.dp)
                )
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Default.SkipNext, contentDescription = "הבא", tint = colors.textPrimary)
            }
        }
    }
}

@Composable
fun StarRatingBar(
    rating: Int,
    onRate: (Int) -> Unit
) {
    val colors = LocalMusicColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (star in 1..5) {
            IconButton(onClick = { onRate(star) }, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (star <= rating) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "דירוג $star",
                    tint = if (star <= rating) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
