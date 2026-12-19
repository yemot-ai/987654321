package com.yemot.offlinemusic.di

import android.content.Context
import androidx.room.Room
import com.yemot.offlinemusic.data.db.*
import com.yemot.offlinemusic.engine.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MusicDatabase {
        return Room.databaseBuilder(
            context,
            MusicDatabase::class.java,
            "offline_music_player.db"
        ).fallbackToDestructiveMigration().build()
    }

    @Provides fun provideSongDao(db: MusicDatabase): SongDao = db.songDao()
    @Provides fun provideLyricsDao(db: MusicDatabase): LyricsDao = db.lyricsDao()
    @Provides fun providePlaylistDao(db: MusicDatabase): PlaylistDao = db.playlistDao()
    @Provides fun provideModelDao(db: MusicDatabase): ModelDao = db.modelDao()
    @Provides fun provideHistoryDao(db: MusicDatabase): HistoryDao = db.historyDao()

    @Provides
    @Singleton
    fun provideModelProvider(
        @ApplicationContext context: Context,
        modelDao: ModelDao
    ): ModelProvider = LocalModelProvider(context, modelDao)

    @Provides
    @Singleton
    fun provideLyricsEngine(
        @ApplicationContext context: Context,
        modelProvider: ModelProvider,
        lyricsDao: LyricsDao,
        songDao: SongDao
    ): LyricsEngine = OfflineLyricsEngineImpl(
        context = context,
        modelProvider = modelProvider,
        lyricsDao = lyricsDao,
        songDao = songDao
    )
}
