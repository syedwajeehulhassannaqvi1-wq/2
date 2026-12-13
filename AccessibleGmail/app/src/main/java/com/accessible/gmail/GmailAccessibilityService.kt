package com.accessible.gmail

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.security.SecureRandom

/**
 * Shows the REAL controls of whatever website or app is open (found by their labels, never
 * by position) in a compact accessible panel at the bottom of the screen. The real page stays
 * visible above it. The user does everything; verification steps are never bypassed, and nothing
 * (passwords included) is saved, logged or copied.
 */
class GmailAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: GmailAccessibilityService? = null

        private const val MAX_CONTROLS = 400
        private const val CHANNEL_ID = "helper_control"
        private const val NOTIF_ID = 1001

        private val SENSITIVE = Regex(
            "(agree|accept|create account|submit|confirm|finish|pay|purchase|buy now|delete|transfer|send money)",
            RegexOption.IGNORE_CASE
        )
        private val VERIFY = Regex(
            "(captcha|verification code|enter the code|verify your phone|not a robot|prove you|security check|suspicious)",
            RegexOption.IGNORE_CASE
        )
        fun showController(): Boolean {
            val s = instance ?: return false
            s.handler.post { s.showWindow() }
            return true
        }
    }

    /** True while the user has the helper switched on. */
    @Volatile
    var helperOn = false

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager

    private var panel: LinearLayout? = null
    private var bubble: View? = null
    private var countsView: TextView? = null
    private var scanLastText = ""
    private var listView: LinearLayout? = null
    private var statusView: TextView? = null
    private var generatedView: TextView? = null

    private var signature = ""
    private var retries = 0
    private var inputOpen = false
    private var pendingConfirm: String? = null
    private var lastControls: List<Control> = emptyList()

    private val autoScan = Runnable { autoRescan() }
    private val manualScan = Runnable { rescanNow() }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        postNotification()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || panel == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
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
        try {
            getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
        } catch (_: Exception) {
        }
        instance = null
        super.onDestroy()
    }

    // ------------------------------------------------------------------
    // Panel (bottom 40% of the screen, never takes keyboard focus)
    // ------------------------------------------------------------------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun makeButton(label: String, action: () -> Unit): Button =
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

    private fun showPanelDelayed() {
        showPanel()
        retries = 0
        handler.postDelayed(manualScan, 2000)
    }

    private fun showPanel() {
        hideBubble()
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
            text = "Accessibility helper"
            textSize = 16f
            setTextColor(Color.BLACK)
        })

        root.addView(row(
            makeButton("Refresh") { rescanNow() },
            makeButton("Scroll down") { scrollPage(true) },
            makeButton("Scroll up") { scrollPage(false) }
        ))
        root.addView(row(makeButton("Generate password") { generatePassword() }))

        val status = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.rgb(0, 70, 150))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        statusView = status
        root.addView(status)

        val counts = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.BLACK)
        }
        countsView = counts
        root.addView(counts)

        val gen = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.BLACK)
            visibility = View.GONE
        }
        generatedView = gen
        root.addView(gen)

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listView = list
        root.addView(
            ScrollView(this).apply { addView(list) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (resources.displayMetrics.heightPixels * 0.4).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM }

        wm.addView(root, params)
        panel = root
        say("Helper is open. Reading the screen.")
    }

    // ------------------------------------------------------------------
    // On/off lives in the notification, not on the screen
    // ------------------------------------------------------------------

    private fun createChannel() {
        try {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID, "Helper control", NotificationManager.IMPORTANCE_LOW
                )
            )
        } catch (_: Exception) {
        }
    }

    fun postNotification() {
        fun pending(action: String, code: Int): PendingIntent =
            PendingIntent.getBroadcast(
                this, code,
                Intent(this, ControlReceiver::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

        val state = if (helperOn) "The accessible window is ON." else "The accessible window is OFF."
        val n = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Accessible Web Helper")
            .setContentText("$state Use the buttons below.")
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    0, "Show accessible window", pending(ControlReceiver.ACTION_SHOW, 1)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    0, "Hide window", pending(ControlReceiver.ACTION_HIDE, 2)
                ).build()
            )
            .build()
        try {
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n)
        } catch (_: Exception) {
        }
    }

    /** Opens the accessible window for the website or app that is on screen. */
    fun showWindow() {
        helperOn = true
        retries = 0
        showPanel()
        postNotification()
        handler.postDelayed(manualScan, 500)
    }

    /** Hides the accessible window. The service itself stays enabled. */
    fun hideWindow() {
        helperOn = false
        closeHelper()
        postNotification()
    }

    fun turnOff() = hideWindow()

    private fun closeHelper() {
        handler.removeCallbacksAndMessages(null)
        generatedView?.text = ""
        lastControls = emptyList()
        removePanel()
        hideBubble()
    }

    private fun removePanel() {
        panel?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        panel = null
        listView = null
        statusView = null
        countsView = null
    }

    private fun hideBubble() {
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

    /** Windows of the app currently on screen (any website in a browser, or any app). */
    private fun pageRoots(): List<AccessibilityNodeInfo> {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        var appPackage: String? = null
        val ws = windows
        if (ws != null) {
            for (w in ws) {
                if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                val r = w.root ?: continue
                val pkg = r.packageName?.toString() ?: continue
                if (pkg == packageName) continue
                if (appPackage == null) appPackage = pkg
                if (pkg == appPackage) roots.add(r)
            }
        }
        if (roots.isEmpty()) {
            val r = rootInActiveWindow
            val pkg = r?.packageName?.toString()
            if (r != null && pkg != null && pkg != packageName) roots.add(r)
        }
        return roots
    }

    private fun diagnostics(): String {
        val ws = windows
        val pkgs = ws?.mapNotNull { it.root?.packageName?.toString() } ?: emptyList()
        return "Debug: windows seen ${ws?.size ?: 0}, apps: " +
            (if (pkgs.isEmpty()) "none" else pkgs.joinToString(", ")) + "."
    }

    private fun scanControls(): List<Control> {
        val roots = pageRoots()
        var out = mutableListOf<Control>()
        scanLastText = ""
        for (r in roots) collect(r, out, 0, true)
        if (out.none { it.kind != Kind.INFO }) {
            out = mutableListOf()
            scanLastText = ""
            for (r in roots) collect(r, out, 0, false)
        }
        return dedupe(out)
    }

    private fun isBrowserUi(n: AccessibilityNodeInfo): Boolean {
        val id = n.viewIdResourceName ?: return false
        return id.startsWith("com.android.chrome:id/")
    }

    private fun collect(
        node: AccessibilityNodeInfo,
        out: MutableList<Control>,
        depth: Int,
        requireVisible: Boolean
    ) {
        if (out.size >= MAX_CONTROLS || depth > 70) return
        if (requireVisible && !node.isVisibleToUser) return
        if (isBrowserUi(node)) return

        val c = classify(node)
        if (c != null) {
            out.add(c)
            if (c.kind == Kind.INFO) scanLastText = c.label.take(40)
            if (c.kind != Kind.INFO) return
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collect(child, out, depth + 1, requireVisible)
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

    private fun guessLabel(n: AccessibilityNodeInfo, kindWord: String): String {
        val r = Rect()
        n.getBoundsInScreen(r)
        val dm = resources.displayMetrics
        val v = when {
            r.centerY() < dm.heightPixels / 3 -> "top"
            r.centerY() < 2 * dm.heightPixels / 3 -> "middle"
            else -> "bottom"
        }
        val h = when {
            r.centerX() < dm.widthPixels / 3 -> "left"
            r.centerX() < 2 * dm.widthPixels / 3 -> "center"
            else -> "right"
        }
        val near = if (scanLastText.isNotBlank()) ", after the text \"$scanLastText\"" else ""
        return "Unnamed $kindWord at $v $h of the screen$near"
    }

    /** Big enough to be a real control, and not the whole page. */
    private fun sizeOk(n: AccessibilityNodeInfo): Boolean {
        val r = Rect()
        n.getBoundsInScreen(r)
        val dm = resources.displayMetrics
        val min = dp(20)
        if (r.width() < min || r.height() < min) return false
        if (r.width() > dm.widthPixels * 0.95 && r.height() > dm.heightPixels * 0.5) return false
        return true
    }

    private fun classify(n: AccessibilityNodeInfo): Control? {
        val cls = n.className?.toString() ?: ""
        val own = (n.text?.toString() ?: "").trim()
        val desc = (n.contentDescription?.toString() ?: "").trim()
        val hint = (n.hintText?.toString() ?: "").trim()
        val role = (n.extras?.getCharSequence("AccessibilityNodeInfo.roleDescription")
            ?.toString() ?: "").lowercase()

        // Text fields
        if (n.isEditable || cls.endsWith("EditText")) {
            val labeledBy = (n.labeledBy?.text?.toString() ?: "").trim()
            val name = listOf(
                desc,
                hint,
                if (n.isShowingHintText) own else "",
                labeledBy
            ).firstOrNull { it.isNotBlank() } ?: guessLabel(n, "edit box")
            val value = if (n.isShowingHintText || n.isPassword) "" else own
            return Control(
                n, Kind.TEXT, name, value,
                password = n.isPassword,
                error = n.error?.toString(),
                guessed = name.startsWith("Unnamed ")
            )
        }

        var label = own.ifBlank { desc }
        if (label.isBlank() && (n.isClickable || n.isFocusable) && n.childCount in 1..6) {
            label = descendantText(n, 0)
        }

        // Checkboxes, radio buttons, switches
        if (n.isCheckable || cls.endsWith("CheckBox") ||
            cls.endsWith("RadioButton") || cls.endsWith("Switch")
        ) {
            return if (label.isNotBlank()) {
                Control(n, Kind.CHECK, label, checked = n.isChecked)
            } else {
                Control(n, Kind.CHECK, guessLabel(n, "checkbox"), checked = n.isChecked, guessed = true)
            }
        }

        // Combo boxes / dropdowns, including ones that screen readers skip
        val comboLike = cls.contains("Spinner") || cls.contains("ComboBox") ||
            cls.contains("AutoComplete") || cls.contains("DropDown") ||
            role.contains("combo") || role.contains("drop") || role.contains("select") ||
            role.contains("pop-up") ||
            hasAction(n, AccessibilityNodeInfo.ACTION_EXPAND) ||
            hasAction(n, AccessibilityNodeInfo.ACTION_COLLAPSE)
        if (comboLike) {
            if (desc.isNotBlank()) return Control(n, Kind.DROPDOWN, desc, value = own)
            if (label.isNotBlank()) return Control(n, Kind.DROPDOWN, label)
            if (sizeOk(n)) {
                return Control(n, Kind.DROPDOWN, guessLabel(n, "combo box"), guessed = true)
            }
        }

        // Buttons and other tappable things
        val tapLike = n.isClickable || n.isLongClickable
        if (tapLike && label.isNotBlank()) {
            return Control(n, Kind.BUTTON, label)
        }
        if (tapLike && sizeOk(n) && n.childCount <= 6) {
            return Control(n, Kind.BUTTON, guessLabel(n, "button"), guessed = true)
        }

        // Plain page text (headings, instructions, error messages)
        val info = own.ifBlank { desc }
        if (info.length > 1 && !n.isClickable) {
            return Control(n, Kind.INFO, info)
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
    // Showing the controls
    // ------------------------------------------------------------------

    private fun scheduleRescan(delayMs: Long) {
        handler.removeCallbacks(manualScan)
        handler.postDelayed(manualScan, delayMs)
    }

    private fun rescanNow() {
        if (panel == null) return
        render(scanControls())
    }

    private fun autoRescan() {
        if (panel == null || inputOpen) return
        val controls = scanControls()
        if (signatureOf(controls) == signature) return
        render(controls)
    }

    private fun render(controls: List<Control>) {
        val l = listView ?: return
        l.removeAllViews()
        pendingConfirm = null
        lastControls = controls
        signature = signatureOf(controls)

        if (controls.none { it.kind != Kind.INFO }) {
            say(
                "No controls found yet. The page may still be loading. ${diagnostics()} " +
                    "Tap Refresh, or use the page directly with TalkBack."
            )
            if (retries < 6) {
                retries++
                scheduleRescan(2000)
            }
        } else {
            retries = 0
            say(describePage(controls))
        }
        val edits = controls.count { it.kind == Kind.TEXT }
        val checks = controls.count { it.kind == Kind.CHECK }
        val combos = controls.count { it.kind == Kind.DROPDOWN }
        val buttons = controls.count { it.kind == Kind.BUTTON }
        val unnamed = controls.count { it.guessed }
        countsView?.text = "Edit boxes: $edits. Checkboxes: $checks. Combo boxes: $combos. " +
            "Buttons: $buttons. Unnamed controls: $unnamed."
        controls.forEach { addRow(l, it) }
    }

    private fun describePage(controls: List<Control>): String {
        val all = controls.joinToString("\n") { it.label + " " + it.value + " " + (it.error ?: "") }
        val errors = controls.count { it.error != null }
        val base = when {
            VERIFY.containsMatchIn(all) ->
                "This page asks for a verification step. Complete it yourself on the page. " +
                    "This app never bypasses it."
            else ->
                "Found ${controls.count { it.kind != Kind.INFO }} controls on this step. " +
                    "If something is missing, scroll or tap Refresh."
        }
        return if (errors > 0) "$base $errors field(s) show an error." else base
    }

    private fun addRow(l: LinearLayout, c: Control) {
        when (c.kind) {
            Kind.INFO -> l.addView(TextView(this).apply {
                text = c.label
                textSize = 15f
                setTextColor(Color.rgb(40, 40, 40))
                setPadding(0, dp(4), 0, dp(2))
            })

            Kind.TEXT -> {
                val shown = when {
                    c.password -> "hidden"
                    c.value.isBlank() -> "empty"
                    else -> c.value
                }
                l.addView(makeButton(
                    "${c.label}${if (c.password) " (password)" else ""}: $shown. Tap to type"
                ) { askText(c) })
                if (c.error != null) {
                    l.addView(TextView(this).apply {
                        text = "Error: ${c.error}"
                        textSize = 14f
                        setTextColor(Color.rgb(180, 0, 0))
                    })
                }
            }

            Kind.CHECK -> l.addView(CheckBox(this).apply {
                text = c.label
                textSize = 15f
                setTextColor(Color.BLACK)
                isChecked = c.checked
                setOnClickListener {
                    if (clickControl(c)) scheduleRescan(700)
                    else say("Could not change ${c.label}. Tap Refresh or use the page directly.")
                }
            })

            Kind.DROPDOWN -> l.addView(makeButton(
                if (c.value.isNotBlank()) "${c.label}: ${c.value}. Open choices"
                else "${c.label}. Open choices"
            ) {
                if (clickControl(c)) {
                    say("Choices are opening. Pick one from the list that appears here.")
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
                        if (clickControl(c)) {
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
    // Typing (small dialog with a real keyboard), then writing into the real page
    // ------------------------------------------------------------------

    private fun askText(c: Control) {
        inputOpen = true
        InputActivity.onDone = { text ->
            inputOpen = false
            if (text != null) {
                say("Entering text in ${c.label}.")
                handler.postDelayed({ applyText(c, text) }, 600)
            }
        }
        try {
            startActivity(
                Intent(this, InputActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(InputActivity.EXTRA_LABEL, c.label)
                    .putExtra(InputActivity.EXTRA_VALUE, if (c.password) "" else c.value)
                    .putExtra(InputActivity.EXTRA_PASSWORD, c.password)
            )
        } catch (_: Exception) {
            inputOpen = false
            InputActivity.onDone = null
            say("Could not open the typing box. Use the page directly with TalkBack.")
        }
    }

    private fun applyText(c: Control, text: String) {
        if (writeText(c, text)) {
            say("Entered in ${c.label}.")
            scheduleRescan(500)
            return
        }
        // The node may be stale after the dialog: find the same field again by its label.
        val fresh = scanControls().firstOrNull { it.kind == Kind.TEXT && it.label == c.label }
        if (fresh != null && writeText(fresh, text)) {
            say("Entered in ${c.label}.")
            scheduleRescan(500)
        } else {
            say("Could not write into ${c.label}. Tap Refresh and try again, or type on the page.")
        }
    }

    private fun writeText(c: Control, text: String): Boolean {
        if (setControlText(c, text)) return true
        c.node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        return setControlText(c, text)
    }

    private fun setControlText(c: Control, text: String): Boolean {
        c.node.refresh()
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return c.node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun clickControl(c: Control): Boolean {
        c.node.refresh()
        if (c.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        c.node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        if (c.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        return tapAt(c.node) // last resort: a real touch at the control's position
    }

    private fun tapAt(n: AccessibilityNodeInfo): Boolean {
        val r = Rect()
        n.getBoundsInScreen(r)
        if (r.isEmpty) return false
        val path = Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            .build()
        setPanelTouchable(false) // so the tap reaches the page, not our own panel
        val ok = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                handler.post { setPanelTouchable(true) }
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                handler.post { setPanelTouchable(true) }
            }
        }, null)
        if (!ok) setPanelTouchable(true)
        return ok
    }

    private fun setPanelTouchable(touchable: Boolean) {
        val p = panel ?: return
        val lp = p.layoutParams as? WindowManager.LayoutParams ?: return
        lp.flags = if (touchable) {
            lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        try { wm.updateViewLayout(p, lp) } catch (_: Exception) {}
    }

    // ------------------------------------------------------------------
    // Scrolling
    // ------------------------------------------------------------------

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
        if (depth > 70 || isBrowserUi(n)) return null
        if (n.isScrollable) return n
        for (i in 0 until n.childCount) {
            val child = n.getChild(i) ?: continue
            val found = firstScrollable(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    // ------------------------------------------------------------------
    // Password generation (SecureRandom, shown once, never stored)
    // ------------------------------------------------------------------

    private fun generatePassword() {
        val fields = lastControls.filter { it.kind == Kind.TEXT && it.password }
        if (fields.isEmpty()) {
            say("No password fields on this step. Go to the password step, then tap Refresh.")
            return
        }
        val pw = randomPassword()
        var ok = 0
        fields.forEach { if (writeText(it, pw)) ok++ }
        generatedView?.apply {
            text = "Generated password (not saved anywhere, write it down): $pw"
            contentDescription = "Generated password: " + spell(pw)
            visibility = View.VISIBLE
        }
        say("Password generated and entered in $ok of ${fields.size} field(s).")
        scheduleRescan(600)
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
