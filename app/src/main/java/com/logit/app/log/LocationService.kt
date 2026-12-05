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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.DetectedActivity
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.logit.app.BuildConfig
import com.logit.app.MainActivity
import com.logit.app.R
import com.logit.app.data.model.GeoPoint
import com.logit.app.util.distanceMeters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LocationService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val stayDetector = StayDetector()

    private var lastPoint: GeoPoint? = null
    private val handler = Handler(Looper.getMainLooper())
    private var isTickRunning = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!LogSession.isRecording) {
                isTickRunning = false
                return
            }
            val point = lastPoint ?: LogSession.recording.value?.points?.lastOrNull()
            if (point != null) {
                val time = System.currentTimeMillis()
                if (stayDetector.addPoint(point, time)) {
                    checkAndPostStayNotification(point)
                }
            }
            handler.postDelayed(this, 30000L)
        }
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (location in result.locations) {
                val lat = location.latitude
                val lng = location.longitude
                val accuracy = if (location.hasAccuracy()) location.accuracy else 0f
                val time = if (location.time > 0) location.time else System.currentTimeMillis()
                val point = GeoPoint(lat, lng)
                val accepted = LogSession.addPoint(point, accuracy, time)
                if (accepted) {
                    lastPoint = point
                    if (stayDetector.addPoint(point, time)) {
                        checkAndPostStayNotification(point)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        LogSession.init(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                stayDetector.reset()
                lastPoint = null
                if (startForegroundNotification()) {
                    if (!LogSession.isRecording) {
                        LogSession.start()
                    }
                    startLocationUpdates()
                    startActivityTransitionUpdates()
                    startStayTick()
                }
            }
            ACTION_STOP -> {
                stopStayTick()
                stopLocationUpdates()
                stopActivityTransitionUpdates()
                cancelStayNotification()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            else -> {
                if (!LogSession.isRecording) {
                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                        val restored = LogSession.restoreIfNeeded(applicationContext)
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            if (restored || LogSession.isRecording) {
                                if (startForegroundNotification()) {
                                    startLocationUpdates()
                                    startActivityTransitionUpdates()
                                    startStayTick()
                                }
                            } else {
                                stopStayTick()
                                stopActivityTransitionUpdates()
                                cancelStayNotification()
                                stopForeground(STOP_FOREGROUND_REMOVE)
                                stopSelf()
                            }
                        }
                    }
                } else {
                    if (startForegroundNotification()) {
                        startLocationUpdates()
                        startActivityTransitionUpdates()
                        startStayTick()
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        stopStayTick()
        stopLocationUpdates()
        stopActivityTransitionUpdates()
        cancelStayNotification()
    }

    private fun startActivityTransitionUpdates() {
        try {
            val transitions = listOf(
                ActivityTransition.Builder()
                    .setActivityType(DetectedActivity.WALKING)
                    .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                    .build(),
                ActivityTransition.Builder()
                    .setActivityType(DetectedActivity.ON_BICYCLE)
                    .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                    .build(),
                ActivityTransition.Builder()
                    .setActivityType(DetectedActivity.IN_VEHICLE)
                    .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                    .build()
            )
            val request = ActivityTransitionRequest(transitions)
            val pendingIntent = getActivityTransitionPendingIntent()
            @android.annotation.SuppressLint("MissingPermission")
            ActivityRecognition.getClient(this).requestActivityTransitionUpdates(request, pendingIntent)
        } catch (e: SecurityException) {
            // permission not granted
        } catch (e: Exception) {
            // ignore
        }
    }

    private fun stopActivityTransitionUpdates() {
        try {
            val pendingIntent = getActivityTransitionPendingIntent()
            @android.annotation.SuppressLint("MissingPermission")
            ActivityRecognition.getClient(this).removeActivityTransitionUpdates(pendingIntent)
        } catch (e: SecurityException) {
            // permission not granted
        } catch (e: Exception) {
            // ignore
        }
    }

    private fun getActivityTransitionPendingIntent(): PendingIntent {
        val intent = Intent(this, ActivityTransitionReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(this, 0, intent, flags)
    }

    private fun startStayTick() {
        if (!isTickRunning) {
            isTickRunning = true
            handler.removeCallbacks(tickRunnable)
            handler.postDelayed(tickRunnable, 30000L)
        }
    }

    private fun stopStayTick() {
        isTickRunning = false
        handler.removeCallbacks(tickRunnable)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundNotification(): Boolean {
        createNotificationChannel()

        val notificationIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_NOTIF_LOGGING
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_log_tab", true)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            notificationIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.location_service_notification_title))
            .setContentText(getString(R.string.location_service_notification_text))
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
                getString(R.string.location_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.location_service_channel_description)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun startLocationUpdates() {
        try {
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L)
                .setMinUpdateDistanceMeters(5f)
                .build()
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            // Permission not granted
        }
    }

    private fun stopLocationUpdates() {
        try {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        } catch (e: Exception) {
            // ignore
        }
    }

    private fun checkAndPostStayNotification(point: GeoPoint) {
        val recording = LogSession.recording.value
        val spots = recording?.spots ?: emptyList()
        val existsNearby = spots.any { spot -> distanceMeters(spot.location, point) <= 100.0 }
        if (!existsNearby) {
            postStayNotification(point.lat, point.lng)
        }
    }

    private fun postStayNotification(lat: Double, lng: Double) {
        createStaysNotificationChannel()

        val intent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_NOTIF_STAY
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_add_spot", true)
            putExtra("lat", lat)
            putExtra("lng", lng)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            STAY_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stayMinutes = BuildConfig.STAY_MINUTES
        val notification = NotificationCompat.Builder(this, STAYS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pin)
            .setContentTitle(getString(R.string.location_service_stay_title, stayMinutes))
            .setContentText(getString(R.string.location_service_stay_text))
            .setColor(ContextCompat.getColor(this, R.color.navy))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(STAY_NOTIFICATION_ID, notification)
    }

    private fun cancelStayNotification() {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(STAY_NOTIFICATION_ID)
    }

    private fun createStaysNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                STAYS_CHANNEL_ID,
                getString(R.string.location_service_stays_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.location_service_stays_channel_description)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val ACTION_START = "com.logit.app.action.START_LOGGING"
        private const val ACTION_STOP = "com.logit.app.action.STOP_LOGGING"
        private const val ACTION_NOTIF_LOGGING = "com.logit.app.action.NOTIF_LOGGING"
        private const val ACTION_NOTIF_STAY = "com.logit.app.action.NOTIF_STAY"
        private const val NOTIFICATION_ID = 1001
        private const val STAY_NOTIFICATION_ID = 1003
        private const val CHANNEL_ID = "logging_channel"
        private const val STAYS_CHANNEL_ID = "stays"

        fun start(context: Context) {
            val intent = Intent(context, LocationService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LocationService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
