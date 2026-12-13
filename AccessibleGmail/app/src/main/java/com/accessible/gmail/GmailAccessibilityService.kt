package com.accessible.gmail

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.security.SecureRandom

/**
 * Mirrors the REAL controls of Google's signup page (found through accessibility
 * nodes, never by position) in an accessible panel. The user types and chooses
 * everything. Nothing is saved, logged or copied. Verification steps are never bypassed.
 */
class GmailAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: GmailAccessibilityService? = null

        private val PAGE_PACKAGES = setOf(
            "com.android.chrome",
            "com.sec.android.app.sbrowser",
            "org.mozilla.firefox",
            "com.microsoft.emmx",
            "com.brave.browser",
            "com.google.android.gms"
        )

        private const val MAX_CONTROLS = 250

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

        fun showController(): Boolean {
            val s = instance ?: return false
            s.handler.post { s.showPanel() }
            return true
        }
    }

    private enum class Kind { INFO, TEXT, CHECK, DROPDOWN, BUTTON }

    private class Control(
        val node: AccessibilityNodeInfo,
        val kind: Kind,
        val label: String,
        val value: String = "",
        val checked: Boolean = false,
        val password: Boolean = false,
        val error: String? = null
    )

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager

    private var panel: LinearLayout? = null
    private var bubble: Button? = null
    private var listView: LinearLayout? = null
    private var statusView: TextView? = null
    private var generatedView: TextView? = null

    private var signature = ""
    private var generatedPassword: String? = null
    private var pendingConfirm: String? = null
    private val passwordEdits = mutableListOf<EditText>()

    private val autoScan = Runnable { autoRescan() }
    private val manualScan = Runnable { rescanNow() }

    // ------------------------------------------------------------------
    // Service lifecycle
    // ------------------------------------------------------------------

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || panel == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in PAGE_PACKAGES) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            handler.removeCallbacks(autoScan)
            handler.postDelayed(autoScan, 1000)
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        closeHelper()
        instance = null
        super.onDestroy()
    }

    // ------------------------------------------------------------------
    // Panel
    // ------------------------------------------------------------------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 13f
            isAllCaps = false
            setOnClickListener { action() }
        }

    private fun showPanel() {
        removeBubble()
        if (panel != null) {
            rescanNow()
            return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }

        root.addView(TextView(this).apply {
            text = "Gmail signup helper"
            textSize = 20f
            setTextColor(Color.BLACK)
        })

        root.addView(row(
            makeButton("Refresh") { rescanNow() },
            makeButton("Scroll down") { scrollPage(true) },
            makeButton("Scroll up") { scrollPage(false) }
        ))
        root.addView(row(
            makeButton("Generate password") { generatePassword() },
            makeButton("Minimize") { minimize() },
            makeButton("Close") { closeHelper() }
        ))

        val status = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.rgb(0, 70, 150))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        statusView = status
        root.addView(status)

        val gen = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.BLACK)
            visibility = View.GONE
        }
        generatedView = gen
        root.addView(gen)

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listView = list
        val scroll = ScrollView(this).apply { addView(list) }
        root.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (resources.displayMetrics.heightPixels * 0.6).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        wm.addView(root, params)
        panel = root

        say("Helper is open. Scanning the page.")
        handler.postDelayed(manualScan, 1500)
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

    private fun minimize() {
        removePanel()
        val b = makeButton("Open Gmail helper") { showPanel() }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM or Gravity.END }
        wm.addView(b, params)
        bubble = b
    }

    private fun closeHelper() {
        handler.removeCallbacksAndMessages(null)
        generatedPassword = null
        generatedView?.text = ""
        passwordEdits.clear()
        removePanel()
        removeBubble()
    }

    private fun removePanel() {
        panel?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        panel = null
        listView = null
        statusView = null
    }

    private fun removeBubble() {
        bubble?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        bubble = null
    }

    private fun say(message: String) {
        statusView?.text = message
    }

    // ------------------------------------------------------------------
    // Scanning the real page
    // ------------------------------------------------------------------

    private fun isPagePackage(n: AccessibilityNodeInfo): Boolean {
        val p = n.packageName?.toString() ?: return false
        return p in PAGE_PACKAGES
    }

    private fun pageRoots(): List<AccessibilityNodeInfo> {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        val ws = windows
        if (ws != null) {
            for (w in ws) {
                val r = w.root ?: continue
                if (isPagePackage(r)) roots.add(r)
            }
        }
        if (roots.isEmpty()) {
            val r = rootInActiveWindow
            if (r != null && isPagePackage(r)) roots.add(r)
        }
        return roots
    }

    private fun scan(): List<Control> {
        val out = mutableListOf<Control>()
        for (r in pageRoots()) collect(r, out, 0)
        return dedupe(out)
    }

    private fun isBrowserUi(n: AccessibilityNodeInfo): Boolean {
        val id = n.viewIdResourceName ?: return false
        return id.startsWith("com.android.chrome:id/")
    }

    private fun collect(node: AccessibilityNodeInfo, out: MutableList<Control>, depth: Int) {
        if (out.size >= MAX_CONTROLS || depth > 70) return
        if (!node.isVisibleToUser) return
        if (isBrowserUi(node)) return

        val c = classify(node)
        if (c != null) {
            out.add(c)
            if (c.kind != Kind.INFO) return // do not descend into interactive controls
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collect(child, out, depth + 1)
        }
    }

    private fun hasAction(n: AccessibilityNodeInfo, id: Int): Boolean =
        n.actionList.any { it.id == id }

    private fun descendantText(n: AccessibilityNodeInfo, depth: Int): String {
        if (depth > 3) return ""
        val parts = mutableListOf<String>()
        for (i in 0 until n.childCount) {
            val c = n.getChild(i) ?: continue
            val t = (c.text?.toString() ?: c.contentDescription?.toString() ?: "").trim()
            if (t.isNotEmpty()) parts.add(t) else parts.add(descendantText(c, depth + 1))
        }
        return parts.filter { it.isNotBlank() }.joinToString(" ").take(120)
    }

    private fun classify(n: AccessibilityNodeInfo): Control? {
        val cls = n.className?.toString() ?: ""
        val own = (n.text?.toString() ?: "").trim()
        val desc = (n.contentDescription?.toString() ?: "").trim()
        val hint = (n.hintText?.toString() ?: "").trim()

        // Text fields
        if (n.isEditable || cls.endsWith("EditText")) {
            val labeledBy = (n.labeledBy?.text?.toString() ?: "").trim()
            val name = listOf(
                desc,
                hint,
                if (n.isShowingHintText) own else "",
                labeledBy
            ).firstOrNull { it.isNotBlank() } ?: "Text field"
            val value = if (n.isShowingHintText || n.isPassword) "" else own
            return Control(
                n, Kind.TEXT, name, value,
                password = n.isPassword,
                error = n.error?.toString()
            )
        }

        var label = own.ifBlank { desc }
        if (label.isBlank() && n.isClickable && n.childCount in 1..4) {
            label = descendantText(n, 0)
        }

        // Checkboxes, radio buttons, switches
        if (n.isCheckable || cls.endsWith("CheckBox") ||
            cls.endsWith("RadioButton") || cls.endsWith("Switch")
        ) {
            return Control(n, Kind.CHECK, label.ifBlank { "Option" }, checked = n.isChecked)
        }

        // Dropdowns / combo boxes
        if (cls.endsWith("Spinner") || hasAction(n, AccessibilityNodeInfo.ACTION_EXPAND)) {
            return if (desc.isNotBlank()) {
                Control(n, Kind.DROPDOWN, desc, value = own)
            } else {
                Control(n, Kind.DROPDOWN, own.ifBlank { "Dropdown" })
            }
        }

        // Buttons and other clickable things with a readable label
        if (n.isClickable && label.isNotBlank()) {
            return Control(n, Kind.BUTTON, label)
        }

        // Plain page text (headings, instructions, error messages)
        if (own.length > 1 && !n.isClickable) {
            return Control(n, Kind.INFO, own)
        }
        return null
    }

    private fun dedupe(list: List<Control>): List<Control> {
        val interactive = list.filter { it.kind != Kind.INFO }.map { it.label.lowercase() }
        val infoTexts = list.filter { it.kind == Kind.INFO }.map { it.label.lowercase() }
        val seen = mutableSetOf<String>()
        val result = mutableListOf<Control>()
        for (c in list) {
            if (c.kind == Kind.INFO) {
                val t = c.label.lowercase()
                if (!seen.add(t)) continue
                if (interactive.any { it.contains(t) }) continue
                if (infoTexts.any { it.length > t.length && it.contains(t) }) continue
            }
            result.add(c)
        }
        return result
    }

    private fun signatureOf(c: List<Control>): String =
        c.joinToString("|") { "${it.kind}:${it.label}" }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    private fun scheduleRescan(delayMs: Long) {
        handler.removeCallbacks(manualScan)
        handler.postDelayed(manualScan, delayMs)
    }

    private fun rescanNow() {
        if (panel == null) return
        render(scan())
    }

    private fun autoRescan() {
        if (panel == null) return
        val controls = scan()
        if (signatureOf(controls) == signature) return
        if (panel?.findFocus() is EditText) {
            say("The page changed. Tap Refresh when you finish typing.")
            return
        }
        render(controls)
    }

    private fun render(controls: List<Control>) {
        val l = listView ?: return
        l.removeAllViews()
        passwordEdits.clear()
        pendingConfirm = null
        signature = signatureOf(controls)

        if (controls.none { it.kind != Kind.INFO }) {
            say(
                "No form controls found. The page may still be loading, or Google may " +
                    "have changed it. Tap Refresh, or use the page directly with TalkBack."
            )
        } else {
            say(describePage(controls))
        }
        controls.forEach { addRow(l, it) }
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
                "Found ${controls.count { it.kind != Kind.INFO }} controls. " +
                    "If something is missing, scroll or tap Refresh."
        }
        return if (errors > 0) "$base $errors field(s) show an error." else base
    }

    private fun addRow(l: LinearLayout, c: Control) {
        when (c.kind) {
            Kind.INFO -> l.addView(TextView(this).apply {
                text = c.label
                textSize = 16f
                setTextColor(Color.rgb(40, 40, 40))
                setPadding(0, dp(6), 0, dp(2))
            })

            Kind.TEXT -> {
                l.addView(TextView(this).apply {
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
                        pushText(c, s?.toString() ?: "")
                    }
                })
                if (c.password) passwordEdits.add(edit)
                l.addView(edit)
                if (c.error != null) {
                    l.addView(TextView(this).apply {
                        text = "Error: ${c.error}"
                        textSize = 15f
                        setTextColor(Color.rgb(180, 0, 0))
                    })
                }
            }

            Kind.CHECK -> l.addView(CheckBox(this).apply {
                text = c.label
                textSize = 16f
                setTextColor(Color.BLACK)
                isChecked = c.checked
                setOnClickListener {
                    c.node.refresh()
                    if (!c.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        say("Could not change ${c.label}. Tap Refresh or use the page directly.")
                    } else {
                        scheduleRescan(700)
                    }
                }
            })

            Kind.DROPDOWN -> l.addView(makeButton(
                if (c.value.isNotBlank()) "${c.label}: ${c.value}. Open choices"
                else "${c.label}. Open choices"
            ) {
                c.node.refresh()
                if (c.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    say("Choices are opening. The list will refresh.")
                    scheduleRescan(900)
                } else {
                    say("Could not open ${c.label}. Tap Refresh or use the page directly.")
                }
            })

            Kind.BUTTON -> {
                val b = makeButton(c.label) {}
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
                        c.node.refresh()
                        if (c.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                            say("Pressed ${c.label}.")
                            scheduleRescan(1200)
                        } else {
                            say("Could not press ${c.label}. Tap Refresh or press it on the page.")
                        }
                    }
                }
                l.addView(b)
            }
        }
    }

    // ------------------------------------------------------------------
    // Actions on the real page
    // ------------------------------------------------------------------

    private fun pushText(c: Control, text: String) {
        c.node.refresh()
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        if (!c.node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            say("Could not write into ${c.label}. Tap Refresh, or type it on the page.")
        }
    }

    private fun scrollPage(forward: Boolean) {
        var target: AccessibilityNodeInfo? = null
        for (r in pageRoots()) {
            target = firstScrollable(r, 0)
            if (target != null) break
        }
        if (target == null) {
            say("Nothing to scroll.")
            return
        }
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        if (target.performAction(action)) {
            say(if (forward) "Scrolled down." else "Scrolled up.")
            scheduleRescan(700)
        } else {
            say("Cannot scroll further.")
        }
    }

    private fun firstScrollable(n: AccessibilityNodeInfo, depth: Int): AccessibilityNodeInfo? {
        if (depth > 70 || !n.isVisibleToUser || isBrowserUi(n)) return null
        if (n.isScrollable) return n
        for (i in 0 until n.childCount) {
            val child = n.getChild(i) ?: continue
            val found = firstScrollable(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    // ------------------------------------------------------------------
    // Password generation (SecureRandom, kept only in memory)
    // ------------------------------------------------------------------

    private fun generatePassword() {
        if (passwordEdits.isEmpty()) {
            say("No password fields are visible. Go to the password step first, then tap Refresh.")
            return
        }
        val pw = randomPassword()
        generatedPassword = pw
        passwordEdits.forEach { it.setText(pw) } // watcher writes it into the page fields
        generatedView?.apply {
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
