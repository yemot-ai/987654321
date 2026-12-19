package com.yemot.offlinemusic.data.db

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

enum class LyricsStatus {
    NONE,
    QUEUED,
    TRANSCRIBING,
    READY,
    MANUALLY_EDITED,
    LOW_CONFIDENCE
}

@Entity(tableName = "songs", indices = [Index("folderPath"), Index("artist"), Index("album")])
data class SongEntity(
    @PrimaryKey val id: Long,
    val contentUri: String,
    val filePath: String,
    val fileName: String,
    val folderPath: String,
    val folderName: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val trackNumber: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val fileHeadHash: String,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val rating: Int = 0,
    val moodTag: String = "כללי",
    val lyricsStatus: String = LyricsStatus.NONE.name,
    val lyricsLanguage: String = "he",
    val lyricsModelUsed: String = "",
    val lyricsConfidence: Float = 0f,
    val lyricsProgress: Int = 0
)

@Entity(tableName = "lyric_lines", indices = [Index("songId")])
data class LyricLineEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val songId: Long,
    val lineIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val confidence: Float = 1.0f,
    val isManuallyEdited: Boolean = false
)

@Fts4(contentEntity = LyricLineEntity::class)
@Entity(tableName = "lyric_lines_fts")
data class LyricLineFtsEntity(
    val songId: Long,
    val text: String
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val accentHex: Long = 0xFFFF7A00
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    indices = [Index("songId")]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: Long,
    val position: Int
)

@Entity(tableName = "installed_models")
data class InstalledModelEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val languageCode: String,
    val modelType: String,
    val filePath: String,
    val sizeBytes: Long,
    val licenseName: String,
    val importedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "listening_history")
data class ListeningHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: Long,
    val playedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "artist_ratings")
data class ArtistRatingEntity(
    @PrimaryKey val artistName: String,
    val rating: Int,
    val skipped: Boolean = false
)
