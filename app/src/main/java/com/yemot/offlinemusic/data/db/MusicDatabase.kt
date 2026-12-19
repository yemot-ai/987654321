package com.yemot.offlinemusic.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        SongEntity::class,
        LyricLineEntity::class,
        LyricLineFtsEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        InstalledModelEntity::class,
        ListeningHistoryEntity::class,
        ArtistRatingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun modelDao(): ModelDao
    abstract fun historyDao(): HistoryDao
}
