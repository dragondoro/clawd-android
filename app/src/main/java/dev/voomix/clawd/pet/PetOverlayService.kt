package dev.voomix.clawd.pet

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.content.pm.ServiceInfo
import dev.voomix.clawd.MainActivity
import dev.voomix.clawd.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PetOverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private val lifecycle = OverlayLifecycle()
    private var petView: PetCharacterView? = null

    override fun onCreate() {
        super.onCreate()
        activeService = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForegroundCompat()

        if (!lifecycle.beginStart(Settings.canDrawOverlays(this))) {
            overlayStateFlow.value = OverlayState.STOPPED
            stopSelf()
            return
        }
        overlayStateFlow.value = OverlayState.STARTING

        val sizeDp = getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getInt(PREFERENCE_PET_SIZE, DEFAULT_PET_SIZE)
            .coerceIn(MIN_PET_SIZE, MAX_PET_SIZE)
        val density = resources.displayMetrics.density
        val startX = dp(18, density)
        val startY = dp(180, density)
        val newPetView = PetCharacterView(
            context = this,
            windowManager = windowManager,
            startX = startX,
            startY = startY,
            sizeDp = sizeDp,
            onOpenSettings = {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
            },
        )
        petView = newPetView

        try {
            windowManager.addView(newPetView, newPetView.layoutParams)
            lifecycle.markVisible()
            overlayStateFlow.value = OverlayState.VISIBLE
        } catch (_: SecurityException) {
            lifecycle.stop()
            overlayStateFlow.value = OverlayState.STOPPED
            petView = null
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (lifecycle.stop()) {
            petView?.let(windowManager::removeView)
        }
        overlayStateFlow.value = OverlayState.STOPPED
        petView = null
        if (activeService === this) activeService = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.pet_notification_channel),
                NotificationManager.IMPORTANCE_LOW,
            )
        )
    }

    private fun startForegroundCompat() {
        val openIntent = PendingIntent.getActivity(
            this,
            REQUEST_OPEN,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            REQUEST_STOP,
            Intent(this, PetOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.star_on)
            .setContentTitle(getString(R.string.pet_notification_title))
            .setContentText(getString(R.string.pet_notification_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    getString(R.string.stop_pet),
                    stopIntent,
                ).build()
            )
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun dp(value: Int, density: Float): Int = (value * density).toInt()

    companion object {
        const val ACTION_START = "dev.voomix.clawd.action.START_PET"
        const val ACTION_STOP = "dev.voomix.clawd.action.STOP_PET"
        private const val CHANNEL_ID = "clawd_pet"
        private const val DEFAULT_PET_SIZE = 104
        private const val MAX_PET_SIZE = 148
        private const val MIN_PET_SIZE = 84
        private const val NOTIFICATION_ID = 7
        private const val PREFERENCES = "clawd_settings"
        private const val PREFERENCE_PET_SIZE = "pet_size_dp"
        private const val REQUEST_OPEN = 10
        private const val REQUEST_STOP = 11

        private val overlayStateFlow = MutableStateFlow(OverlayState.STOPPED)
        val overlayState: StateFlow<OverlayState> = overlayStateFlow.asStateFlow()

        @Volatile
        private var activeService: PetOverlayService? = null

        val isRunning: Boolean
            get() = overlayState.value == OverlayState.VISIBLE

        fun updatePetSize(context: Context, sizeDp: Int) {
            val safeSize = sizeDp.coerceIn(MIN_PET_SIZE, MAX_PET_SIZE)
            context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .edit()
                .putInt(PREFERENCE_PET_SIZE, safeSize)
                .apply()
            activeService?.petView?.resize(safeSize)
        }

        fun celebrateIfVisible() {
            activeService
                ?.takeIf { it.lifecycle.state == OverlayState.VISIBLE }
                ?.petView
                ?.celebrate()
        }
    }
}
