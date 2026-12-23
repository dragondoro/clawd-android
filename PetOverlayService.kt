package dev.voomix.clawd.pet

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.FrameLayout
import dev.voomix.clawd.MainActivity
import dev.voomix.clawd.R

class PetOverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private var petView: PetView? = null
    private val channelId = "clawd_pet"

    override fun onCreate() {
        super.onCreate()
        createNotification()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        petView = PetView(this)
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            dp(92), dp(104), type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(18); y = dp(180) }
        windowManager.addView(petView, params)
    }

    private fun createNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(channelId, "Clawd pet", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.star_on).setContentTitle("Clawd is hanging out")
            .setContentText("Tap to open Clawd settings").setContentIntent(open).setOngoing(true).build()
        startForeground(7, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY
    override fun onDestroy() { petView?.let { windowManager.removeView(it) }; petView = null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private inner class PetView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var downX = 0f; private var downY = 0f; private var startX = 0; private var startY = 0
        private val params get() = layoutParams as WindowManager.LayoutParams
        private var blink = false
        private val blinkRunnable = object : Runnable {
            override fun run() { blink = !blink; invalidate(); postDelayed(this, if (blink) 160L else 2800L) }
        }
        init { postDelayed(blinkRunnable, 1200L) }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val s = width / 100f
            canvas.save(); canvas.scale(s, s)
            // Temporary original-style placeholder character. Replace with approved sprite sheets.
            paint.color = Color.rgb(204,107,74); canvas.drawRoundRect(14f, 18f, 86f, 88f, 26f, 26f, paint)
            paint.color = Color.rgb(30,24,20)
            if (blink) {
                paint.strokeWidth = 5f
                canvas.drawLine(31f, 48f, 42f, 48f, paint); canvas.drawLine(58f, 48f, 69f, 48f, paint)
            } else {
                canvas.drawCircle(37f, 48f, 5f, paint); canvas.drawCircle(63f, 48f, 5f, paint)
            }
            paint.color = Color.WHITE; canvas.drawCircle(35f, 46f, 1.7f, paint); canvas.drawCircle(61f, 46f, 1.7f, paint)
            canvas.restore()
        }
        override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { downX = event.rawX; downY = event.rawY; startX = params.x; startY = params.y; return true }
                MotionEvent.ACTION_MOVE -> { params.x = startX + (event.rawX - downX).toInt(); params.y = startY + (event.rawY - downY).toInt(); windowManager.updateViewLayout(this, params); return true }
                MotionEvent.ACTION_UP -> { performClick(); return true }
            }
            return true
        }
        override fun performClick(): Boolean {
            super.performClick()
            val intent = Intent(this@PetOverlayService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent); return true
        }
    }
}
