package com.accessible.gmail

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button

/**
 * Finds the REAL controls of Google's signup page (by their labels, never by position)
 * and performs the user's actions on them. The input screen itself is HelperActivity,
 * because a real Activity can show the keyboard while an overlay window cannot.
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
            "com.chrome.beta",
            "com.chrome.dev",
            "com.chrome.canary",
            "com.opera.browser",
            "com.kiwibrowser.browser",
            "com.vivaldi.browser",
            "com.duckduckgo.mobile.android",
            "com.google.android.gms"
        )

        private const val MAX_CONTROLS = 250

        fun showController(): Boolean {
            val s = instance ?: return false
            s.handler.post {
                s.helperEnabled = true
                s.showBubble()
                s.handler.postDelayed({ s.launchHelper() }, 2500)
            }
            return true
        }
    }

    /** Set by HelperActivity while it is on screen. Called (debounced) when the page changes. */
    var pageListener: (() -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private var bubble: Button? = null
    private var helperEnabled = false

    private val notifyChange = Runnable { pageListener?.invoke() }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || pageListener == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in PAGE_PACKAGES) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            handler.removeCallbacks(notifyChange)
            handler.postDelayed(notifyChange, 1000)
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        closeHelper()
        instance = null
        super.onDestroy()
    }

    // ------------------------------------------------------------------
    // Launcher bubble (no keyboard needed, so an overlay is fine here)
    // ------------------------------------------------------------------

    fun showBubble() {
        if (!helperEnabled || bubble != null) return
        val b = Button(this).apply {
            text = "Open Gmail helper"
            textSize = 16f
            isAllCaps = false
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.rgb(255, 224, 130))
            setOnClickListener { launchHelper() }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM or Gravity.END }
        try {
            wm.addView(b, params)
            bubble = b
        } catch (_: Exception) {
        }
    }

    fun hideBubble() {
        bubble?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        bubble = null
    }

    fun launchHelper() {
        if (!helperEnabled) return
        try {
            startActivity(
                Intent(this, HelperActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            // If Android refuses, the bubble stays available for the user to tap.
        }
    }

    fun closeHelper() {
        helperEnabled = false
        hideBubble()
        handler.removeCallbacksAndMessages(null)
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

    fun diagnostics(): String {
        val ws = windows
        val pkgs = ws?.mapNotNull { it.root?.packageName?.toString() } ?: emptyList()
        return "Debug: windows seen ${ws?.size ?: 0}, apps: " +
            (if (pkgs.isEmpty()) "none" else pkgs.joinToString(", ")) + "."
    }

    fun scanControls(): List<Control> {
        val roots = pageRoots()
        var out = mutableListOf<Control>()
        for (r in roots) collect(r, out, 0, true)
        if (out.none { it.kind != Kind.INFO }) {
            // Fallback: some devices report nodes behind another window as not visible.
            out = mutableListOf()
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
            if (c.kind != Kind.INFO) return // do not descend into interactive controls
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

    // ------------------------------------------------------------------
    // Actions on the real page (all requested by the user in HelperActivity)
    // ------------------------------------------------------------------

    fun clickControl(c: Control): Boolean {
        c.node.refresh()
        return c.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    fun setControlText(c: Control, text: String): Boolean {
        c.node.refresh()
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return c.node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    /** Returns null if nothing scrolls, otherwise whether the scroll happened. */
    fun scrollPage(forward: Boolean): Boolean? {
        var target: AccessibilityNodeInfo? = null
        for (r in pageRoots()) {
            target = firstScrollable(r, 0)
            if (target != null) break
        }
        if (target == null) return null
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        return target.performAction(action)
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
}
