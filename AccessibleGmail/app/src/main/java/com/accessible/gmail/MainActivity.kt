package com.accessible.gmail

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        layout.addView(TextView(this).apply {
            text = "Accessible Web Helper"
            textSize = 24f
        })

        layout.addView(TextView(this).apply {
            textSize = 16f
            text = "Option A, the Accessible Browser: press the first button. It opens Google's signup page " +
                "and lists every field, checkbox, dropdown and button of the page below it. " +
                "These act on the real page. No accessibility service is needed for this.\n\n" +
                "Option B, any other website or app:\n" +
                "Step 1: turn on the accessibility service.\n" +
                "Step 2: allow notifications.\n" +
                "Step 3: open any website or app yourself. Pull down the notification " +
                "shade and press \"Show accessible window\". A window opens at the bottom " +
                "with every field, checkbox, radio button, dropdown and button of that " +
                "screen, and the real page stays visible above.\n" +
                "To turn it off, press \"Hide window\" in the same notification.\n" +
                "To type, tap a field in the window: a small box with a keyboard opens. " +
                "Press OK and the text goes into the real page.\n" +
                "You do everything yourself. Verification steps such as CAPTCHA and codes " +
                "are never bypassed. Nothing is stored or sent anywhere."
        })

        layout.addView(Button(this).apply {
            text = "Open the Accessible Browser (best for creating a Gmail account)"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, BrowserActivity::class.java))
            }
        })

        layout.addView(Button(this).apply {
            text = "1. Open Accessibility settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        layout.addView(Button(this).apply {
            text = "If the switch is dimmed: open App info"
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                )
                status.text = "In App info, open the three-dot menu and choose " +
                    "Allow restricted settings. Then go back and turn the service on."
            }
        })

        layout.addView(Button(this).apply {
            text = "2. Allow notifications / show the notification again"
            setOnClickListener {
                askNotificationPermission()
                val svc = GmailAccessibilityService.instance
                if (svc == null) {
                    status.text = "The accessibility service is not running yet. Use button 1 first."
                } else {
                    svc.postNotification()
                    status.text = "Notification posted. Pull down the notification shade."
                }
            }
        })

        layout.addView(Button(this).apply {
            text = "Stop the accessibility service completely"
            setOnClickListener {
                val svc = GmailAccessibilityService.instance
                if (svc == null) {
                    status.text = "The service is not running."
                } else {
                    svc.hideWindow()
                    svc.disableSelf()
                    status.text = "The accessibility service is stopped. To use it again, " +
                        "turn it on in Accessibility settings."
                }
            }
        })

        status = TextView(this).apply {
            textSize = 16f
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        layout.addView(status)

        setContentView(ScrollView(this).apply { addView(layout) })
        askNotificationPermission()
    }

    override fun onResume() {
        super.onResume()
        GmailAccessibilityService.instance?.postNotification()
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }
}
