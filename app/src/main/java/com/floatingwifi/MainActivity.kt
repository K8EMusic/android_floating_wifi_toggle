package com.floatingwifi

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Simple setup screen: grant the overlay permission, then start/stop the bubble. */
class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var permissionButton: Button
    private lateinit var startButton: Button
    private lateinit var stopButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (20 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        column.addView(TextView(this).apply {
            text = "Puts a small floating button on top of every app. " +
                "Tap it to turn Wi-Fi off or on. Drag it to move it.\n\n" +
                "Green = Wi-Fi on · Red = Wi-Fi off · Yellow = switching\n\n" +
                "To hide it, use \"Hide button\" in its notification or the Stop button below."
            textSize = 16f
        })

        status = TextView(this).apply {
            textSize = 16f
            setPadding(0, pad, 0, pad / 2)
        }
        column.addView(status)

        permissionButton = Button(this).apply {
            text = "Allow \"Display over other apps\""
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }
        column.addView(permissionButton)

        startButton = Button(this).apply {
            text = "Start floating button"
            setOnClickListener {
                startForegroundService(Intent(this@MainActivity, FloatingButtonService::class.java))
                // Drop back to whatever was open before (e.g. the game).
                moveTaskToBack(true)
            }
        }
        column.addView(startButton)

        stopButton = Button(this).apply {
            text = "Stop floating button"
            setOnClickListener {
                stopService(Intent(this@MainActivity, FloatingButtonService::class.java))
                // isRunning flips in the service's onDestroy, so refresh shortly after.
                postDelayed({ refresh() }, 200)
            }
        }
        column.addView(stopButton)

        setContentView(ScrollView(this).apply { addView(column) })
        column.gravity = Gravity.TOP
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val canOverlay = Settings.canDrawOverlays(this)
        val running = FloatingButtonService.isRunning
        status.text = when {
            !canOverlay -> "Step 1: allow this app to display over other apps."
            running -> "The floating button is running."
            else -> "Ready. Press Start, then switch to your game."
        }
        permissionButton.isEnabled = !canOverlay
        startButton.isEnabled = canOverlay && !running
        stopButton.isEnabled = running
    }
}
