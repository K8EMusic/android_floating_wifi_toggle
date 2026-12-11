package com.floatingwifi

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import kotlin.math.hypot

/**
 * Foreground service that draws a small draggable bubble over every other app.
 * Tap the bubble to toggle Wi-Fi, drag it to move it.
 */
class FloatingButtonService : Service() {

    companion object {
        const val ACTION_STOP = "com.floatingwifi.action.STOP"
        private const val CHANNEL_ID = "floating_button"
        private const val NOTIFICATION_ID = 1
        private const val PREFS = "bubble"
        private const val BUBBLE_SIZE_DP = 52
        private const val IDLE_ALPHA = 0.8f

        private const val COLOR_ON = 0xFF2E7D32.toInt()      // green
        private const val COLOR_OFF = 0xFFC62828.toInt()     // red
        private const val COLOR_CHANGING = 0xFFF9A825.toInt() // amber

        @Volatile
        var isRunning = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private lateinit var wifiManager: WifiManager
    private lateinit var params: WindowManager.LayoutParams
    private var bubble: ImageView? = null
    private var fallbackHintShown = false

    private val wifiReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = updateBubble()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        wifiManager = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager

        // Must be called promptly after startForegroundService().
        startForeground(NOTIFICATION_ID, buildNotification())

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow \"Display over other apps\" first", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }

        addBubble()
        registerReceiver(wifiReceiver, IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION))
        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        if (isRunning) {
            unregisterReceiver(wifiReceiver)
        }
        isRunning = false
        bubble?.let { windowManager.removeView(it) }
        bubble = null
        super.onDestroy()
    }

    // ---------------------------------------------------------------- bubble

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun addBubble() {
        val size = dp(BUBBLE_SIZE_DP)
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)

        params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("x", 0)
            y = prefs.getInt("y", resources.displayMetrics.heightPixels / 3)
        }

        val view = ImageView(this).apply {
            val pad = dp(13)
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL }
            alpha = IDLE_ALPHA
            elevation = dp(4).toFloat()
            contentDescription = "Toggle Wi-Fi"
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        view.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var downRawX = 0f
            private var downRawY = 0f
            private var dragging = false

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        downRawX = event.rawX
                        downRawY = event.rawY
                        dragging = false
                        v.alpha = 1f
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - downRawX
                        val dy = event.rawY - downRawY
                        if (!dragging && hypot(dx, dy) > touchSlop) dragging = true
                        if (dragging) {
                            params.x = startX + dx.toInt()
                            params.y = startY + dy.toInt()
                            windowManager.updateViewLayout(v, params)
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        v.alpha = IDLE_ALPHA
                        if (dragging) {
                            prefs.edit().putInt("x", params.x).putInt("y", params.y).apply()
                        } else {
                            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            toggleWifi()
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> v.alpha = IDLE_ALPHA
                }
                return true
            }
        })

        windowManager.addView(view, params)
        bubble = view
        updateBubble()
    }

    private fun updateBubble() {
        val view = bubble ?: return
        val (color, icon) = when (wifiManager.wifiState) {
            WifiManager.WIFI_STATE_ENABLED -> COLOR_ON to R.drawable.ic_wifi
            WifiManager.WIFI_STATE_DISABLED -> COLOR_OFF to R.drawable.ic_wifi_off
            else -> COLOR_CHANGING to R.drawable.ic_wifi // enabling / disabling / unknown
        }
        (view.background as GradientDrawable).setColor(color)
        view.setImageResource(icon)
    }

    // ---------------------------------------------------------------- wifi

    private fun toggleWifi() {
        val enable = !wifiManager.isWifiEnabled

        // Works on Android 10+ only because this app targets SDK 28.
        @Suppress("DEPRECATION")
        val accepted = wifiManager.setWifiEnabled(enable)

        if (accepted) {
            bubble?.let { (it.background as GradientDrawable).setColor(COLOR_CHANGING) }
        } else {
            openWifiPanelFallback()
        }
    }

    /** Used if the phone refuses the direct toggle (some OEM builds do). */
    private fun openWifiPanelFallback() {
        if (!fallbackHintShown) {
            fallbackHintShown = true
            Toast.makeText(
                this,
                "This phone blocked the direct toggle, so the Wi-Fi panel will open instead",
                Toast.LENGTH_LONG
            ).show()
        }
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Settings.Panel.ACTION_WIFI
        } else {
            Settings.ACTION_WIFI_SETTINGS
        }
        try {
            startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Toast.makeText(this, "Couldn't open Wi-Fi settings", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------------------------------------------------------- notification

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Floating button", NotificationManager.IMPORTANCE_LOW)
        )

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, FloatingButtonService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_wifi)
            .setContentTitle("Floating Wi-Fi button is on")
            .setContentText("Tap the bubble to toggle Wi-Fi. Drag to move it.")
            .setContentIntent(openApp)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_wifi_off),
                    "Hide button",
                    stop
                ).build()
            )
            .build()
    }
}
