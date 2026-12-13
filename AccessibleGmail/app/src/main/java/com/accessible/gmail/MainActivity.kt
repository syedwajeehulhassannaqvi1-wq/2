package com.accessible.gmail

import android.app.Activity
import android.content.Intent
import android.net.Uri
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
            text = "Step 1: turn on the accessibility service.\n" +
                "Step 2: press Start helper, then open any website or app yourself.\n" +
                "Step 3: tap the yellow button \"Make page accessible\" at the bottom right. " +
                "A panel opens at the bottom with every field, checkbox, radio button, " +
                "dropdown and button of that screen, and the real page stays visible above.\n" +
                "To type, tap a field in the panel: a small box with a keyboard opens. " +
                "Press OK and the text goes into the real page.\n" +
                "You do everything yourself. Verification steps such as CAPTCHA and codes " +
                "are never bypassed. Nothing is stored or sent anywhere."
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
            text = "2. Start helper"
            setOnClickListener {
                status.text = if (GmailAccessibilityService.showController()) {
                    "Helper is on. Open your website or app now, then tap the yellow " +
                        "Make page accessible button."
                } else {
                    "The accessibility service is not running yet. Use button 1 and turn on " +
                        "Accessible Web Helper first."
                }
            }
        })

        status = TextView(this).apply {
            textSize = 16f
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        layout.addView(status)

        setContentView(ScrollView(this).apply { addView(layout) })
    }
}
