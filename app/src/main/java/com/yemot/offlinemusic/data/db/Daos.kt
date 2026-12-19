package com.yemot.offlinemusic.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    fun observeAllSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavoriteSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY dateAddedSec DESC LIMIT :limit")
    fun observeRecentlyAdded(limit: Int = 20): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE playCount > 0 ORDER BY playCount DESC LIMIT :limit")
    fun observeMostPlayed(limit: Int = 20): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE lyricsStatus IN ('READY', 'MANUALLY_EDITED', 'LOW_CONFIDENCE') ORDER BY title COLLATE NOCASE ASC")
    fun observeSongsWithLyrics(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE lastPlayedMs > 0 ORDER BY lastPlayedMs DESC LIMIT 1")
    fun observeLastPlayedSong(): Flow<SongEntity?>

    @Query("SELECT * FROM songs WHERE id = :songId")
    suspend fun getSongById(songId: Long): SongEntity?

    @Query("SELECT * FROM songs WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' OR album LIKE '%' || :query || '%' OR folderName LIKE '%' || :query || '%'")
    suspend fun searchMetadata(query: String): List<SongEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(songs: List<SongEntity>)

    @Update
    suspend fun updateSong(song: SongEntity)

    @Query("UPDATE songs SET isFavorite = :fav WHERE id = :songId")
    suspend fun setFavorite(songId: Long, fav: Boolean)

    @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedMs = :nowMs WHERE id = :songId")
    suspend fun recordPlay(songId: Long, nowMs: Long = System.currentTimeMillis())

    @Query("UPDATE songs SET lastPositionMs = :posMs WHERE id = :songId")
    suspend fun updateLastPosition(songId: Long, posMs: Long)

    @Query("UPDATE songs SET lyricsStatus = :status, lyricsProgress = :progress WHERE id = :songId")
    suspend fun updateLyricsProgress(songId: Long, status: String, progress: Int)

    @Query("UPDATE songs SET lyricsStatus = :status, lyricsLanguage = :lang, lyricsModelUsed = :model, lyricsConfidence = :confidence, lyricsProgress = 100 WHERE id = :songId")
    suspend fun updateLyricsCompleted(
        songId: Long,
        status: String,
        lang: String,
        model: String,
        confidence: Float
    )
}

@Dao
interface LyricsDao {
    @Query("SELECT * FROM lyric_lines WHERE songId = :songId ORDER BY startMs ASC, lineIndex ASC")
    fun observeLyricsForSong(songId: Long): Flow<List<LyricLineEntity>>

    @Query("SELECT * FROM lyric_lines WHERE songId = :songId ORDER BY startMs ASC, lineIndex ASC")
    suspend fun getLyricsForSong(songId: Long): List<LyricLineEntity>

    @Query("DELETE FROM lyric_lines WHERE songId = :songId")
    suspend fun deleteLyricsForSong(songId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLyrics(lines: List<LyricLineEntity>)

    @Transaction
    suspend fun replaceLyrics(songId: Long, lines: List<LyricLineEntity>) {
        deleteLyricsForSong(songId)
        insertLyrics(lines)
    }

    @Query("""
        SELECT lyric_lines.* FROM lyric_lines
        JOIN lyric_lines_fts ON lyric_lines.rowId = lyric_lines_fts.rowid
        WHERE lyric_lines_fts MATCH :ftsQuery
        LIMIT 60
    """)
    suspend fun searchInsideLyrics(ftsQuery: String): List<LyricLineEntity>
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSongToPlaylist(ref: PlaylistSongCrossRef)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)

    @Query("""
        SELECT songs.* FROM songs
        INNER JOIN playlist_songs ON songs.id = playlist_songs.songId
        WHERE playlist_songs.playlistId = :playlistId
        ORDER BY playlist_songs.position ASC
    """)
    fun observeSongsInPlaylist(playlistId: Long): Flow<List<SongEntity>>
}

@Dao
interface ModelDao {
    @Query("SELECT * FROM installed_models ORDER BY importedAtMs DESC")
    fun observeInstalledModels(): Flow<List<InstalledModelEntity>>

    @Query("SELECT * FROM installed_models")
    suspend fun getInstalledModels(): List<InstalledModelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModel(model: InstalledModelEntity)

    @Query("DELETE FROM installed_models WHERE id = :id")
    suspend fun deleteModel(id: String)
}

@Dao
interface HistoryDao {
    @Insert
    suspend fun insertHistory(entry: ListeningHistoryEntity)

    @Query("SELECT * FROM listening_history ORDER BY playedAtMs DESC LIMIT 100")
    fun observeHistory(): Flow<List<ListeningHistoryEntity>>

    @Query("SELECT * FROM artist_ratings")
    fun observeArtistRatings(): Flow<List<ArtistRatingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtistRating(rating: ArtistRatingEntity)
}
