package com.accessible.gmail

import android.app.Activity
import android.content.ActivityNotFoundException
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
            text = "Accessible Gmail Creator"
            textSize = 24f
        })

        layout.addView(TextView(this).apply {
            textSize = 16f
            text = "Step 1: turn on the accessibility service.\n" +
                "Step 2: press Start. Google's real signup page opens in your browser, " +
                "and a helper panel appears at the bottom with every field, checkbox, " +
                "radio button, dropdown and button of that page.\n" +
                "You type and choose everything yourself. Verification steps such as " +
                "CAPTCHA, codes and phone checks must be completed by you."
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
            text = "2. Start: open Google signup and helper"
            setOnClickListener { startFlow() }
        })

        status = TextView(this).apply {
            textSize = 16f
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        layout.addView(status)

        setContentView(ScrollView(this).apply { addView(layout) })
    }

    private fun startFlow() {
        if (GmailAccessibilityService.instance == null) {
            status.text = "The accessibility service is not running yet. " +
                "Use button 1 and turn on Accessible Gmail Creator first."
            return
        }
        openSignupPage()
        GmailAccessibilityService.showController()
        status.text = "Signup page is opening. The helper screen will open by itself in a few seconds. If it does not, press the Open Gmail helper button floating on screen."
    }

    private fun openSignupPage() {
        val uri = Uri.parse("https://accounts.google.com/signup")
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, uri).setPackage("com.android.chrome")
            )
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }
    }
}
