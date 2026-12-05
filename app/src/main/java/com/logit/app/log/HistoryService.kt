package com.logit.app.log

import android.app.ForegroundServiceStartNotAllowedException
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.logit.app.MainActivity
import com.logit.app.R
import com.logit.app.log.db.HistoryPointDao
import com.logit.app.log.db.HistoryPointEntity
import com.logit.app.log.db.LogDatabase
import com.logit.app.util.FilterResult
import com.logit.app.util.LocationFix
import com.logit.app.util.filterLocation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class HistoryService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var dao: HistoryPointDao? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recordingObserverJob: Job? = null
    private var isLocationUpdatesActive = false

    private var lastKeptPoint: LocationFix? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (location in result.locations) {
                val lat = location.latitude
                val lng = location.longitude
                val accuracy = if (location.hasAccuracy()) location.accuracy else 0f
                val time = if (location.time > 0) location.time else System.currentTimeMillis()
                val fix = LocationFix(lat, lng, accuracy, time)
                val filterResult = filterLocation(lastKeptPoint, fix)
                when (filterResult) {
                    is FilterResult.Ignored -> {
                        // ignore bad fix
                    }
                    is FilterResult.Accepted -> {
                        lastKeptPoint = fix
                        val now = System.currentTimeMillis()
                        val point = HistoryPointEntity(
                            lat = lat,
                            lng = lng,
                            time = time
                        )
                        val cutoff = HistoryRange.calculateThirtyDayCutoff(now)
                        ioScope.launch {
                            dao?.insertPointAndDeleteOld(point, cutoff)
                        }
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        dao = LogDatabase.getInstance(this).historyPointDao()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                if (startForegroundNotification()) {
                    observeLogSession()
                }
            }
            ACTION_STOP -> {
                stopLocationUpdates()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            else -> {
                if (LocationHistoryPreferences.isEnabled(this)) {
                    if (startForegroundNotification()) {
                        observeLogSession()
                    }
                } else {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        stopLocationUpdates()
        recordingObserverJob?.cancel()
        serviceScope.cancel()
        ioScope.cancel()
    }

    private fun observeLogSession() {
        recordingObserverJob?.cancel()
        recordingObserverJob = serviceScope.launch {
            LogSession.recording.collect { recording ->
                val isRecording = recording != null
                if (isRecording) {
                    stopLocationUpdates()
                } else {
                    if (LocationHistoryPreferences.isEnabled(this@HistoryService)) {
                        startLocationUpdates()
                    }
                }
            }
        }
    }

    private fun startForegroundNotification(): Boolean {
        createNotificationChannel()

        val notificationIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_NOTIF_HISTORY
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            notificationIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.history_service_notification_title))
            .setContentText(getString(R.string.history_service_notification_text))
            .setSmallIcon(R.drawable.ic_compass)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
            return true
        } catch (e: SecurityException) {
            stopSelf()
            return false
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                stopSelf()
                return false
            }
            throw e
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.history_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.history_service_channel_description)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun startLocationUpdates() {
        if (isLocationUpdatesActive) return
        try {
            val locationRequest = LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                UPDATE_INTERVAL_MS
            )
                .setMinUpdateDistanceMeters(MIN_DISTANCE_METERS)
                .setMinUpdateIntervalMillis(60_000)
                .build()
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
            isLocationUpdatesActive = true
        } catch (e: SecurityException) {
            // Permission not granted
        }
    }

    private fun stopLocationUpdates() {
        if (!isLocationUpdatesActive) return
        try {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        } catch (e: Exception) {
            // ignore
        } finally {
            isLocationUpdatesActive = false
        }
    }

    companion object {
        private const val ACTION_START = "com.logit.app.action.START_HISTORY"
        private const val ACTION_STOP = "com.logit.app.action.STOP_HISTORY"
        private const val ACTION_NOTIF_HISTORY = "com.logit.app.action.NOTIF_HISTORY"
        private const val NOTIFICATION_ID = 1002
        private const val CHANNEL_ID = "history_channel"

        const val UPDATE_INTERVAL_MS = 120_000L // 2 minutes
        const val MIN_DISTANCE_METERS = 50f // 50 m
        const val THIRTY_DAYS_MS = 30L * 24 * 60 * 60 * 1000L // 30 days in ms

        fun start(context: Context) {
            val intent = Intent(context, HistoryService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, HistoryService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
