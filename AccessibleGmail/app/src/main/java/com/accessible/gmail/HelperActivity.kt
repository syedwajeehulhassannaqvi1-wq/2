package com.accessible.gmail

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.security.SecureRandom

/**
 * A translucent but REAL screen shown over the browser. The real Google signup page stays
 * open behind it. Every control of the current step is listed here with an accessible
 * label; what you type or choose is applied to the real page. Keyboard works normally.
 */
class HelperActivity : Activity() {

    companion object {
        private val SENSITIVE = Regex(
            "(agree|accept|create account|submit|confirm|finish)",
            RegexOption.IGNORE_CASE
        )
        private val VERIFY = Regex(
            "(captcha|verification code|enter the code|verify your phone|not a robot|prove you|security check|suspicious)",
            RegexOption.IGNORE_CASE
        )
        private val DONE = Regex(
            "(welcome to google|account (has been|was) created)",
            RegexOption.IGNORE_CASE
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var generated: TextView

    private var signature = ""
    private var pendingConfirm: String? = null
    private var closing = false
    private var retries = 0
    private val passwordEdits = mutableListOf<EditText>()

    private val refreshRunnable = Runnable { refresh(force = true) }
    private val autoRunnable = Runnable { refresh(force = false) }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // ------------------------------------------------------------------
    // Setup
    // ------------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Only the bottom 40% of the screen is our window. The top 60% stays the real web page,
        // so Android keeps the real page available to the accessibility service.
        window.setGravity(Gravity.BOTTOM)
        window.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (resources.displayMetrics.heightPixels * 0.4).toInt()
        )

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }

        panel.addView(TextView(this).apply {
            text = "Gmail signup helper"
            textSize = 16f
            setTextColor(Color.BLACK)
        })

        panel.addView(row(
            button("Refresh") { refresh(force = true) },
            button("Scroll down") { scroll(true) },
            button("Scroll up") { scroll(false) },
            button("Reopen page") { reopenSignup() }
        ))
        panel.addView(row(
            button("Generate password") { generatePassword() },
            button("Back to page") { finish() },
            button("Close helper") { closeHelper() }
        ))

        status = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.rgb(0, 70, 150))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        panel.addView(status)

        generated = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.BLACK)
            visibility = View.GONE
        }
        panel.addView(generated)

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(
            ScrollView(this).apply { addView(list) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        setContentView(panel)
    }

    override fun onResume() {
        super.onResume()
        val svc = GmailAccessibilityService.instance
        svc?.hideBubble()
        svc?.pageListener = {
            handler.removeCallbacks(autoRunnable)
            handler.post(autoRunnable)
        }
        retries = 0
        say("Reading the page.")
        handler.postDelayed(refreshRunnable, 800)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacksAndMessages(null)
        val svc = GmailAccessibilityService.instance
        svc?.pageListener = null
        if (!closing) svc?.showBubble()
    }

    private fun reopenSignup() {
        val uri = Uri.parse("https://accounts.google.com/signup")
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, uri)
                    .setPackage("com.android.chrome")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: ActivityNotFoundException) {
            startActivity(
                Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        // The helper hides; tap the floating "Open Gmail helper" button when the page is up.
        finish()
    }

    private fun closeHelper() {
        closing = true
        generatedClear()
        GmailAccessibilityService.instance?.closeHelper()
        finish()
    }

    private fun generatedClear() {
        generated.text = ""
        generated.visibility = View.GONE
        passwordEdits.clear()
    }

    // ------------------------------------------------------------------
    // Small UI helpers
    // ------------------------------------------------------------------

    private fun button(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(4), dp(4), dp(4), dp(4))
            setOnClickListener { action() }
        }

    private fun row(vararg buttons: Button): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            buttons.forEach {
                addView(
                    it,
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
            }
        }

    private fun say(message: String) {
        status.text = message
    }

    private fun scheduleRefresh(delayMs: Long) {
        handler.removeCallbacks(refreshRunnable)
        handler.postDelayed(refreshRunnable, delayMs)
    }

    // ------------------------------------------------------------------
    // Reading and showing the current step
    // ------------------------------------------------------------------

    private fun signatureOf(c: List<Control>): String =
        c.joinToString("|") { "${it.kind}:${it.label}" }

    /** force = rebuild always; otherwise rebuild only if the page really changed. */
    private fun refresh(force: Boolean) {
        val svc = GmailAccessibilityService.instance
        if (svc == null) {
            say("The accessibility service is not running. Turn it on in Accessibility settings.")
            return
        }
        val controls = svc.scanControls()
        if (!force) {
            if (signatureOf(controls) == signature) return
            if (currentFocus is EditText) {
                say("The page changed. Tap Refresh when you finish typing.")
                return
            }
        }
        render(controls)
    }

    private fun render(controls: List<Control>) {
        list.removeAllViews()
        passwordEdits.clear()
        pendingConfirm = null
        signature = signatureOf(controls)

        if (controls.none { it.kind != Kind.INFO }) {
            val diag = GmailAccessibilityService.instance?.diagnostics() ?: ""
            say(
                "No form controls found yet. The page may still be loading. $diag " +
                    "Tap Refresh, or tap Back to page and use it directly with TalkBack."
            )
            if (retries < 6) {
                retries++
                scheduleRefresh(2000)
            }
        } else {
            retries = 0
            say(describePage(controls))
        }
        controls.forEach { addRow(it) }
    }

    private fun describePage(controls: List<Control>): String {
        val all = controls.joinToString("\n") { it.label + " " + it.value + " " + (it.error ?: "") }
        val errors = controls.count { it.error != null }
        val base = when {
            VERIFY.containsMatchIn(all) ->
                "Google is asking for a verification step. Complete it yourself on the page. " +
                    "This app never bypasses it."
            DONE.containsMatchIn(all) ->
                "The page appears to show that signup finished. Please confirm on the page itself."
            else ->
                "Found ${controls.count { it.kind != Kind.INFO }} controls on this step. " +
                    "If something is missing, scroll or tap Refresh."
        }
        return if (errors > 0) "$base $errors field(s) show an error." else base
    }

    private fun addRow(c: Control) {
        when (c.kind) {
            Kind.INFO -> list.addView(TextView(this).apply {
                text = c.label
                textSize = 16f
                setTextColor(Color.rgb(40, 40, 40))
                setPadding(0, dp(6), 0, dp(2))
            })

            Kind.TEXT -> {
                list.addView(TextView(this).apply {
                    text = c.label + if (c.password) " (password)" else ""
                    textSize = 16f
                    setTextColor(Color.BLACK)
                    setPadding(0, dp(8), 0, 0)
                })
                val edit = EditText(this).apply {
                    hint = c.label
                    setSingleLine(true)
                    setTextColor(Color.BLACK)
                    inputType = if (c.password) {
                        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    } else {
                        InputType.TYPE_CLASS_TEXT
                    }
                    setText(c.value)
                }
                edit.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        val ok = GmailAccessibilityService.instance
                            ?.setControlText(c, s?.toString() ?: "") ?: false
                        if (!ok) {
                            say("Could not write into ${c.label}. Tap Refresh, or use the page directly.")
                        }
                    }
                })
                if (c.password) passwordEdits.add(edit)
                list.addView(edit)
                if (c.error != null) {
                    list.addView(TextView(this).apply {
                        text = "Error: ${c.error}"
                        textSize = 15f
                        setTextColor(Color.rgb(180, 0, 0))
                    })
                }
            }

            Kind.CHECK -> list.addView(CheckBox(this).apply {
                text = c.label
                textSize = 16f
                setTextColor(Color.BLACK)
                isChecked = c.checked
                setOnClickListener {
                    val ok = GmailAccessibilityService.instance?.clickControl(c) ?: false
                    if (ok) scheduleRefresh(700)
                    else say("Could not change ${c.label}. Tap Refresh or use the page directly.")
                }
            })

            Kind.DROPDOWN -> list.addView(button(
                if (c.value.isNotBlank()) "${c.label}: ${c.value}. Open choices"
                else "${c.label}. Open choices"
            ) {
                val ok = GmailAccessibilityService.instance?.clickControl(c) ?: false
                if (ok) {
                    say("Choices are opening. Pick one from the list that appears below.")
                    scheduleRefresh(900)
                } else {
                    say("Could not open ${c.label}. Tap Refresh or use the page directly.")
                }
            })

            Kind.BUTTON -> {
                val b = button(c.label) {}
                b.setOnClickListener {
                    if (SENSITIVE.containsMatchIn(c.label) && pendingConfirm != c.label) {
                        pendingConfirm = c.label
                        b.text = "Tap again to confirm: ${c.label}"
                        say("Tap again to confirm: ${c.label}")
                        handler.postDelayed({
                            if (pendingConfirm == c.label) {
                                pendingConfirm = null
                                b.text = c.label
                            }
                        }, 6000)
                    } else {
                        pendingConfirm = null
                        val ok = GmailAccessibilityService.instance?.clickControl(c) ?: false
                        if (ok) {
                            say("Pressed ${c.label}.")
                            scheduleRefresh(1200)
                        } else {
                            say("Could not press ${c.label}. Tap Refresh or press it on the page.")
                        }
                    }
                }
                list.addView(b)
            }
        }
    }

    // ------------------------------------------------------------------
    // Scrolling and password
    // ------------------------------------------------------------------

    private fun scroll(forward: Boolean) {
        when (GmailAccessibilityService.instance?.scrollPage(forward)) {
            null -> say("Nothing to scroll.")
            true -> {
                say(if (forward) "Scrolled down." else "Scrolled up.")
                scheduleRefresh(700)
            }
            false -> say("Cannot scroll further.")
        }
    }

    private fun generatePassword() {
        if (passwordEdits.isEmpty()) {
            say("No password fields on this step. Go to the password step, then tap Refresh.")
            return
        }
        val pw = randomPassword()
        passwordEdits.forEach { it.setText(pw) } // watcher writes it into the real page
        generated.apply {
            text = "Generated password (not saved anywhere, write it down): $pw"
            contentDescription = "Generated password: " + spell(pw)
            visibility = View.VISIBLE
        }
        say("Password generated and entered in ${passwordEdits.size} field(s).")
    }

    private fun randomPassword(): String {
        val rnd = SecureRandom()
        val lower = "abcdefghijkmnopqrstuvwxyz"
        val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        val digits = "23456789"
        val symbols = "!@#\$%&*"
        val all = lower + upper + digits + symbols
        val chars = mutableListOf(
            lower[rnd.nextInt(lower.length)],
            upper[rnd.nextInt(upper.length)],
            digits[rnd.nextInt(digits.length)],
            symbols[rnd.nextInt(symbols.length)]
        )
        repeat(14) { chars.add(all[rnd.nextInt(all.length)]) }
        chars.shuffle(rnd)
        return chars.joinToString("")
    }

    private fun spell(pw: String): String = pw.map { ch ->
        when {
            ch.isUpperCase() -> "capital $ch"
            ch == '!' -> "exclamation mark"
            ch == '@' -> "at sign"
            ch == '#' -> "hash"
            ch == '$' -> "dollar sign"
            ch == '%' -> "percent"
            ch == '&' -> "ampersand"
            ch == '*' -> "star"
            else -> ch.toString()
        }
    }.joinToString(", ")
}
