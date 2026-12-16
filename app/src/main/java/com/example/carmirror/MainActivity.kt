package com.example.carmirror

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val captureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            if (res.resultCode == RESULT_OK && res.data != null) {
                val i = Intent(this, CaptureService::class.java)
                    .putExtra("code", res.resultCode)
                    .putExtra("data", res.data)
                ContextCompat.startForegroundService(this, i)
            }
        }

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { askCapture() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        root.addView(TextView(this).apply {
            text = "Car Mirror (debug only)\n\n" +
                "Isolated mode (recommended): the app you pick runs on its own display sized to " +
                "the car screen, so it is fullscreen there and your phone stays free.\n\n" +
                "1. Enable the accessibility service (touch from the car).\n" +
                "2. Connect Android Auto and open Car Mirror from the car's navigation apps.\n" +
                "3. Tap \"Launch app on car display\" and pick an app.\n\n" +
                "Mirror mode (checkbox off) mirrors the phone screen instead; use " +
                "\"Start screen capture\" for it."
            textSize = 15f
        })
        root.addView(CheckBox(this).apply {
            text = "Isolated mode (phone stays free)"
            isChecked = MirrorBridge.isIsolatedPref(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                MirrorBridge.setIsolatedPref(this@MainActivity, checked)
                Toast.makeText(
                    this@MainActivity,
                    "Reconnect the car (or reopen Car Mirror in the car) to apply",
                    Toast.LENGTH_LONG
                ).show()
            }
        })
        root.addView(Button(this).apply {
            text = "1. Accessibility settings"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        root.addView(Button(this).apply {
            text = "Launch app on car display"
            setOnClickListener { pickApp() }
        })
        root.addView(Button(this).apply {
            text = "Start screen capture (mirror mode only)"
            setOnClickListener { startFlow() }
        })
        root.addView(Button(this).apply {
            text = "Stop capture"
            setOnClickListener { stopService(Intent(this@MainActivity, CaptureService::class.java)) }
        })
        setContentView(root)
    }

    private fun pickApp() {
        if (MirrorBridge.isolatedDisplayId() < 0) {
            Toast.makeText(
                this,
                "Isolated display not ready. Turn on isolated mode, connect Android Auto and open Car Mirror in the car.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(query, 0)
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
        val labels = apps.map { it.loadLabel(pm).toString() }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Launch on car display")
            .setItems(labels) { _, which ->
                val ai = apps[which].activityInfo
                val launch = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setClassName(ai.packageName, ai.name)
                val err = MirrorBridge.launchOnDisplay(this, launch)
                if (err != null) {
                    AlertDialog.Builder(this)
                        .setTitle("Launch failed")
                        .setMessage("$err\n\nYou can fall back to mirror mode.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Use mirror mode") { _, _ ->
                            MirrorBridge.setIsolatedPref(this, false)
                            Toast.makeText(
                                this,
                                "Mirror mode enabled. Reconnect the car and start screen capture.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        .show()
                }
            }
            .show()
    }

    private fun startFlow() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            askCapture()
        }
    }

    private fun askCapture() {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        captureLauncher.launch(mpm.createScreenCaptureIntent())
    }
}
