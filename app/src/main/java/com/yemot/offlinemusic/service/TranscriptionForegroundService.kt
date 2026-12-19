package com.yemot.offlinemusic.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.yemot.offlinemusic.data.db.SongDao
import com.yemot.offlinemusic.data.prefs.SettingsRepository
import com.yemot.offlinemusic.engine.LyricsEngine
import com.yemot.offlinemusic.engine.TranscriptionRequest
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.ConcurrentLinkedDeque
import javax.inject.Inject

@AndroidEntryPoint
class TranscriptionForegroundService : Service() {

    @Inject lateinit var lyricsEngine: LyricsEngine
    @Inject lateinit var songDao: SongDao
    @Inject lateinit var settingsRepository: SettingsRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var workerJob: Job? = null

    companion object {
        private const val CHANNEL_ID = "lyrics_transcription_channel"
        private const val NOTIF_ID = 4021
        const val EXTRA_SONG_ID = "song_id"
        const val EXTRA_PRIORITY = "priority"
        const val ACTION_CANCEL = "com.yemot.offlinemusic.CANCEL_TRANSCRIPTION"

        private val queue = ConcurrentLinkedDeque<Long>()

        fun enqueueSong(context: Context, songId: Long, highPriority: Boolean = true) {
            if (highPriority) {
                queue.remove(songId)
                queue.addFirst(songId)
            } else if (!queue.contains(songId)) {
                queue.addLast(songId)
            }
            val intent = Intent(context, TranscriptionForegroundService::class.java).apply {
                putExtra(EXTRA_SONG_ID, songId)
                putExtra(EXTRA_PRIORITY, highPriority)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            queue.clear()
            lyricsEngine.cancelCurrent()
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIF_ID, buildNotification("מכין תור תמלול אופליין...", 0))

        if (workerJob?.isActive != true) {
            workerJob = serviceScope.launch {
                processQueue()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun processQueue() {
        val settings = settingsRepository.settingsFlow.first()
        while (queue.isNotEmpty()) {
            if (settings.transcribeChargingOnly && !isDeviceCharging()) {
                updateNotification("מושהה — ממתין לטעינה", 0)
                break
            }
            if (isBatteryCriticallyLow()) {
                updateNotification("מושהה — סוללה נמוכה", 0)
                break
            }

            val songId = queue.pollFirst() ?: break
            val song = songDao.getSongById(songId) ?: continue
            updateNotification("מתמלל: ${song.title}", 15)

            lyricsEngine.transcribe(
                TranscriptionRequest(
                    song = song,
                    languageHint = settings.defaultLanguage,
                    speedMode = settings.speedMode,
                    useVocalSeparation = settings.vocalSeparationEnabled
                )
            )
        }
    }

    private fun isDeviceCharging(): Boolean {
        val status = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun isBatteryCriticallyLow(): Boolean {
        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return pct in 1..14
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "תמלול מילים באופליין",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String, progress: Int): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("מנוע תמלול אופליין")
            .setContentText(text)
            .setOngoing(true)
            .setProgress(100, progress, progress == 0)
            .build()
    }

    private fun updateNotification(text: String, progress: Int) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification(text, progress))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        workerJob?.cancel()
        lyricsEngine.releaseResources()
        serviceScope.cancel()
        super.onDestroy()
    }
}
