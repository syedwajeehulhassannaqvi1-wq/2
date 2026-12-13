package com.accessible.gmail

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.SecureRandom

/**
 * A small browser. The real page is shown in the upper part. Every checkbox, radio button,
 * edit box, dropdown, combo box, button and link of the page is read from the page's real
 * HTML (DOM) and listed below as normal Android controls. Typing, ticking, choosing and
 * pressing act on the REAL HTML elements of the page. Nothing is saved or sent anywhere
 * by this app; it only loads the pages you open.
 */
class BrowserActivity : Activity() {

    private class Item(
        val index: Int,
        val kind: String,
        val label: String,
        val value: String,
        val checked: Boolean,
        val password: Boolean,
        val disabled: Boolean,
        val error: String,
        val options: List<Triple<String, String, Boolean>>,
        val unnamed: Boolean
    )

    companion object {
        private val SENSITIVE = Regex(
            "(agree|accept|create account|submit|confirm|finish|pay|purchase|buy now|delete|transfer|send money)",
            RegexOption.IGNORE_CASE
        )
        private val VERIFY = Regex(
            "(captcha|verification code|enter the code|verify your phone|not a robot|prove you|security check|suspicious)",
            RegexOption.IGNORE_CASE
        )

        // Finds every interactive element of the real page, even ones with no proper label.
        private val SCAN_JS = """
(function(){
  window.__ah = [];
  function vis(e){
    var r = e.getBoundingClientRect();
    if (r.width < 2 || r.height < 2) return false;
    var s = window.getComputedStyle(e);
    if (s.visibility === 'hidden' || s.display === 'none') return false;
    return true;
  }
  function txt(e){ return (e.innerText || e.textContent || '').replace(/\s+/g, ' ').trim(); }
  function byIds(ids){
    return ids.split(/\s+/).map(function(id){ var x = document.getElementById(id); return x ? txt(x) : ''; }).join(' ').trim();
  }
  function nameOf(e){
    var n = e.getAttribute('aria-label'); if (n && n.trim()) return n.trim();
    var lb = e.getAttribute('aria-labelledby'); if (lb) { var t = byIds(lb); if (t) return t; }
    if (e.labels && e.labels.length) { var t2 = txt(e.labels[0]); if (t2) return t2; }
    var w = e.closest ? e.closest('label') : null; if (w) { var t3 = txt(w); if (t3) return t3; }
    var ph = e.getAttribute('placeholder'); if (ph) return ph;
    var ti = e.getAttribute('title'); if (ti) return ti;
    var al = e.getAttribute('alt'); if (al) return al;
    if (e.tagName === 'INPUT' && (e.type === 'button' || e.type === 'submit' || e.type === 'reset') && e.value) return e.value;
    var t4 = txt(e); if (t4) return t4.slice(0, 80);
    if (e.name) return e.name;
    if (e.id) return e.id;
    return '';
  }
  var okRoles = {button:1,link:1,checkbox:1,radio:1,'switch':1,combobox:1,textbox:1,searchbox:1,option:1,menuitem:1,tab:1,menuitemcheckbox:1,menuitemradio:1,spinbutton:1};
  var nodes = document.querySelectorAll('input,textarea,select,button,a[href],summary,[role],[onclick],[tabindex],[data-value],[contenteditable=true]');
  var picked = [];
  for (var n = 0; n < nodes.length && picked.length < 400; n++) {
    var e = nodes[n], tag = e.tagName, role = (e.getAttribute('role') || '').toLowerCase();
    var type = (e.type || '').toLowerCase();
    if (tag === 'INPUT' && type === 'hidden') continue;
    var formCtl = (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT');
    var isRole = !!okRoles[role];
    var other = (tag === 'BUTTON' || tag === 'A' || tag === 'SUMMARY');
    var weak = !formCtl && !isRole && !other && !e.isContentEditable;
    if (weak && !e.hasAttribute('onclick') && !e.hasAttribute('data-value') && !(e.hasAttribute('tabindex') && e.tabIndex >= 0)) continue;
    if (!vis(e)) continue;
    var nm = nameOf(e);
    if (weak && !nm) continue;
    picked.push({e: e, nm: nm, tag: tag, role: role, type: type, weak: weak});
  }
  var res = [];
  for (var k = 0; k < picked.length; k++) {
    var p = picked[k], el = p.e;
    if (p.weak) {
      var contains = false;
      for (var m = 0; m < picked.length; m++) { if (m !== k && el.contains(picked[m].e)) { contains = true; break; } }
      if (contains) continue;
    }
    var kind, o = null, val = '', chk = false, pw = false;
    if (p.tag === 'SELECT') {
      kind = 'select'; o = [];
      for (var j = 0; j < el.options.length; j++) {
        var op = el.options[j];
        o.push([op.value, (op.text || '').trim(), op.selected]);
        if (op.selected) val = (op.text || '').trim();
      }
    } else if (p.tag === 'INPUT' && (p.type === 'checkbox' || p.type === 'radio')) {
      kind = 'check'; chk = el.checked;
    } else if (p.role === 'checkbox' || p.role === 'radio' || p.role === 'switch' || p.role === 'menuitemcheckbox' || p.role === 'menuitemradio') {
      kind = 'check'; chk = el.getAttribute('aria-checked') === 'true';
    } else if (p.tag === 'TEXTAREA' || (p.tag === 'INPUT' && ['button','submit','reset','image','file','color','range'].indexOf(p.type) < 0) || p.role === 'textbox' || p.role === 'searchbox' || el.isContentEditable) {
      kind = 'text'; pw = (p.type === 'password');
      val = pw ? '' : (el.value !== undefined ? el.value : txt(el));
    } else if (p.role === 'combobox' || el.getAttribute('aria-haspopup') === 'listbox' || el.getAttribute('aria-haspopup') === 'true' || (el.getAttribute('aria-expanded') !== null && p.tag !== 'A' && p.tag !== 'SUMMARY' && p.role !== 'tab')) {
      kind = 'combo'; val = txt(el).slice(0, 60);
    } else if (p.tag === 'A' || p.role === 'link') {
      kind = 'link';
    } else {
      kind = 'button';
    }
    var er = '';
    if (el.getAttribute('aria-invalid') === 'true') {
      var d = el.getAttribute('aria-describedby');
      if (d) er = byIds(d);
      if (!er) er = 'Invalid';
    }
    var dis = !!(el.disabled || el.getAttribute('aria-disabled') === 'true');
    window.__ah.push(el);
    res.push({i: window.__ah.length - 1, k: kind, n: (p.nm || '').slice(0, 120), v: String(val).slice(0, 200), c: chk, p: pw, d: dis, e: er, o: o});
  }
  var info = [], hs = document.querySelectorAll('h1,h2,h3,[role=heading],[role=alert],[aria-live=assertive]');
  for (var h = 0; h < hs.length && info.length < 8; h++) {
    if (vis(hs[h])) { var t5 = txt(hs[h]); if (t5 && info.indexOf(t5.slice(0, 160)) < 0) info.push(t5.slice(0, 160)); }
  }
  return {items: res, info: info, title: document.title, url: location.href};
})()
"""
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var web: WebView
    private lateinit var urlEdit: EditText
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var counts: TextView
    private lateinit var generated: TextView

    private lateinit var filterEdit: EditText
    private lateinit var findEdit: EditText
    private var lastItems: List<Item> = emptyList()
    private var lastInfo: List<String> = emptyList()
    private var lastTitle = ""
    private var typeFilter = "all"
    private var highlightNew = false
    private var highlightTries = 0
    private var knownKeys: Set<String> = emptySet()
    private val typeButtons = mutableMapOf<String, Button>()
    private var signature = ""
    private var pendingConfirm: String? = null
    private val passwordEdits = mutableListOf<EditText>()
    private val listEdits = mutableListOf<EditText>()

    private val poll = object : Runnable {
        override fun run() {
            scan(false)
            handler.postDelayed(this, 1500)
        }
    }
    private val forceScan = Runnable { scan(true) }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // ------------------------------------------------------------------
    // Screen
    // ------------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(6), dp(2), dp(6), dp(2))
        }
        urlEdit = EditText(this).apply {
            hint = "Search, or type a web address"
            setSingleLine(true)
            setSelectAllOnFocus(true)
            setTextColor(Color.BLACK)
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_GO
            setText("https://accounts.google.com/signup")
            setOnEditorActionListener { _, _, _ ->
                go()
                true
            }
        }
        bar.addView(urlEdit, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(button("Go") { go() })
        bar.addView(button("Back") { if (web.canGoBack()) web.goBack() else finish() })
        root.addView(bar)

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val scheme = request?.url?.scheme
                    return scheme != "http" && scheme != "https"
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (url != null && !urlEdit.hasFocus()) urlEdit.setText(url)
                    scanSoon(700)
                }
            }
        }
        web.setFindListener { _, matches, done ->
            if (done) {
                say(
                    if (matches == 0) "No matches on the page."
                    else "$matches matches. The first one is highlighted on the page."
                )
            }
        }
        CookieManager.getInstance().setAcceptCookie(true)
        root.addView(
            web,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.3f)
        )

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        root.addView(
            panel,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        panel.addView(row(
            button("Refresh") { scan(true) },
            button("Page down") { web.pageDown(false); scanSoon(600) },
            button("Page up") { web.pageUp(false); scanSoon(600) },
            button("Generate password") { generatePassword() }
        ))

        val typeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            "all" to "All",
            "edit" to "Edit boxes",
            "check" to "Checkboxes",
            "combo" to "Combo boxes",
            "button" to "Buttons"
        ).forEach { (key, name) ->
            val b = button(name) {
                typeFilter = key
                render(lastItems, lastInfo, lastTitle)
            }
            b.textSize = 11f
            typeButtons[key] = b
            typeRow.addView(
                b,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
        }
        panel.addView(typeRow)

        filterEdit = EditText(this).apply {
            hint = "Filter the list below (type a word)"
            setSingleLine(true)
            setTextColor(Color.BLACK)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    render(lastItems, lastInfo, lastTitle)
                }
            })
        }
        panel.addView(filterEdit)

        findEdit = EditText(this).apply {
            hint = "Find text on the page"
            setSingleLine(true)
            setTextColor(Color.BLACK)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, _, _ ->
                findOnPage()
                true
            }
        }
        val findRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        findRow.addView(findEdit, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        findRow.addView(button("Find") { findOnPage() })
        findRow.addView(button("Next match") { web.findNext(true) })
        panel.addView(findRow)

        counts = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.BLACK)
        }
        panel.addView(counts)

        status = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.rgb(0, 70, 150))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        panel.addView(status)

        generated = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.BLACK)
            visibility = View.GONE
        }
        panel.addView(generated)

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(
            ScrollView(this).apply { addView(list) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        setContentView(root)
        say("Loading the page.")
        go()
    }

    override fun onResume() {
        super.onResume()
        handler.postDelayed(poll, 1500)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(poll)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        generated.text = ""
        web.destroy()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    // ------------------------------------------------------------------
    // Small helpers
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

    private fun go() {
        var u = urlEdit.text.toString().trim()
        if (u.isEmpty()) return
        u = if (u.contains(" ") || !u.contains(".")) {
            "https://www.google.com/search?q=" + URLEncoder.encode(u, "UTF-8")
        } else if (!u.contains("://")) {
            "https://$u"
        } else {
            u
        }
        web.loadUrl(u)
        urlEdit.clearFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(urlEdit.windowToken, 0)
        say("Loading the page.")
    }

    private fun scanSoon(delayMs: Long) {
        handler.removeCallbacks(forceScan)
        handler.postDelayed(forceScan, delayMs)
    }

    // ------------------------------------------------------------------
    // Reading the real page (DOM)
    // ------------------------------------------------------------------

    private fun scan(force: Boolean) {
        web.evaluateJavascript(SCAN_JS) { raw ->
            if (raw == null || raw == "null") return@evaluateJavascript
            val obj = try { JSONObject(raw) } catch (e: Exception) { return@evaluateJavascript }
            val items = mutableListOf<Item>()
            val arr = obj.optJSONArray("items") ?: JSONArray()
            for (n in 0 until arr.length()) {
                val o = arr.getJSONObject(n)
                val opts = mutableListOf<Triple<String, String, Boolean>>()
                val oa = o.optJSONArray("o")
                if (oa != null) {
                    for (j in 0 until oa.length()) {
                        val t = oa.getJSONArray(j)
                        opts.add(Triple(t.optString(0), t.optString(1), t.optBoolean(2)))
                    }
                }
                val kind = o.optString("k")
                var name = o.optString("n")
                val unnamed = name.isBlank()
                if (unnamed) name = "Unnamed $kind"
                items.add(
                    Item(
                        o.optInt("i"), kind, name, o.optString("v"), o.optBoolean("c"),
                        o.optBoolean("p"), o.optBoolean("d"), o.optString("e"), opts, unnamed
                    )
                )
            }
            val info = mutableListOf<String>()
            val ia = obj.optJSONArray("info") ?: JSONArray()
            for (n in 0 until ia.length()) info.add(ia.optString(n))

            val sig = items.joinToString("|") { it.kind + ":" + it.label }
            if (!force) {
                if (sig == signature) return@evaluateJavascript
                if (listEdits.any { it.hasFocus() }) return@evaluateJavascript
            }
            render(items, info, obj.optString("title"))
        }
    }

    private fun render(items: List<Item>, info: List<String>, title: String) {
        lastItems = items
        lastInfo = info
        lastTitle = title
        list.removeAllViews()
        passwordEdits.clear()
        listEdits.clear()
        pendingConfirm = null
        signature = items.joinToString("|") { it.kind + ":" + it.label }

        val edits = items.count { it.kind == "text" }
        val checks = items.count { it.kind == "check" }
        val combos = items.count { it.kind == "select" || it.kind == "combo" }
        val buttons = items.count { it.kind == "button" }
        val links = items.count { it.kind == "link" }
        val unnamed = items.count { it.unnamed }
        counts.text = "Edit boxes: $edits. Checkboxes and radio buttons: $checks. " +
            "Combo boxes: $combos. Buttons: $buttons. Links: $links. Unnamed: $unnamed."

        val all = items.joinToString("\n") { it.label + " " + it.error } + info.joinToString("\n")
        say(
            when {
                items.isEmpty() -> "No controls found. The page may still be loading. Tap Refresh."
                VERIFY.containsMatchIn(all) ->
                    "This page asks for a verification step. Complete it yourself on the page. " +
                        "This app never bypasses it."
                else -> "Found ${items.size} controls on this page."
            }
        )

        updateTypeButtons(items)
        val q = filterEdit.text.toString().trim().lowercase()
        val shown = items.filter { matchesType(it) }.filter {
            q.isEmpty() || it.label.lowercase().contains(q) || it.value.lowercase().contains(q)
        }
        var rest = shown
        var message: String? = null

        if (highlightNew) {
            val fresh = items.filter { (it.kind + ":" + it.label) !in knownKeys }
            if (fresh.isNotEmpty()) {
                addInfo("Choices that just appeared (${fresh.size}). Pick one:")
                fresh.forEach { addRow(it) }
                addInfo("Everything else on the page:")
                rest = shown.filter { (it.kind + ":" + it.label) in knownKeys }
                message = "${fresh.size} new choices appeared at the top of the list."
                highlightNew = false
            } else {
                highlightTries++
                if (highlightTries >= 4) {
                    highlightNew = false
                    message = "No new choices appeared. This combo box may open a list that " +
                        "is not part of the page's HTML. Tap Refresh to look again."
                }
            }
        }

        if (q.isEmpty() && typeFilter == "all") {
            if (title.isNotBlank() && !highlightNew && message == null) addInfo("Page: $title")
            rest.forEach { addRow(it) }
        } else {
            message = message ?: "Showing ${rest.size} of ${items.size} controls."
            rest.forEach { addRow(it) }
        }
        if (message != null) say(message)
    }

    private fun matchesType(it: Item): Boolean = when (typeFilter) {
        "edit" -> it.kind == "text"
        "check" -> it.kind == "check"
        "combo" -> it.kind == "select" || it.kind == "combo"
        "button" -> it.kind == "button" || it.kind == "link"
        else -> true
    }

    private fun updateTypeButtons(items: List<Item>) {
        val n = mapOf(
            "all" to items.size,
            "edit" to items.count { it.kind == "text" },
            "check" to items.count { it.kind == "check" },
            "combo" to items.count { it.kind == "select" || it.kind == "combo" },
            "button" to items.count { it.kind == "button" || it.kind == "link" }
        )
        val names = mapOf(
            "all" to "All", "edit" to "Edit boxes", "check" to "Checkboxes",
            "combo" to "Combo boxes", "button" to "Buttons"
        )
        typeButtons.forEach { (key, b) ->
            val mark = if (key == typeFilter) "[x] " else ""
            b.text = "$mark${names[key]} (${n[key]})"
        }
    }

    private fun findOnPage() {
        val q = findEdit.text.toString().trim()
        if (q.isEmpty()) {
            web.clearMatches()
            return
        }
        web.findAllAsync(q)
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(findEdit.windowToken, 0)
    }

    private fun addInfo(text: String) {
        list.addView(TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(Color.rgb(40, 40, 40))
            setPadding(0, dp(4), 0, dp(2))
        })
    }

    private fun addRow(item: Item) {
        val suffix = if (item.disabled) " (disabled)" else ""
        when (item.kind) {
            "text" -> {
                list.addView(TextView(this).apply {
                    text = item.label + (if (item.password) " (password)" else "") + suffix
                    textSize = 15f
                    setTextColor(Color.BLACK)
                    setPadding(0, dp(6), 0, 0)
                })
                val edit = EditText(this).apply {
                    hint = item.label
                    setSingleLine(true)
                    setTextColor(Color.BLACK)
                    isEnabled = !item.disabled
                    inputType = if (item.password) {
                        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    } else {
                        InputType.TYPE_CLASS_TEXT
                    }
                    setText(item.value)
                }
                val push = Runnable { jsSet(item.index, edit.text.toString()) }
                edit.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        handler.removeCallbacks(push)
                        handler.postDelayed(push, 250)
                    }
                })
                listEdits.add(edit)
                if (item.password) passwordEdits.add(edit)
                list.addView(edit)
                if (item.error.isNotBlank()) addError(item.error)
            }

            "check" -> list.addView(CheckBox(this).apply {
                text = item.label + suffix
                textSize = 15f
                setTextColor(Color.BLACK)
                isChecked = item.checked
                isEnabled = !item.disabled
                setOnClickListener {
                    jsClick(item.index)
                    say("Changed ${item.label}.")
                    scanSoon(500)
                }
            })

            "select" -> list.addView(button(
                "${item.label}: ${item.value.ifBlank { "nothing chosen" }}. Choose$suffix"
            ) { showChoices(item) })

            "combo" -> list.addView(button(
                "${item.label}${if (item.value.isNotBlank()) ": " + item.value else ""}. Open choices$suffix"
            ) {
                knownKeys = lastItems.map { it.kind + ":" + it.label }.toSet()
                highlightNew = true
                highlightTries = 0
                jsClick(item.index)
                say("Choices are opening. New choices will appear at the top of the list.")
                scanSoon(800)
            })

            else -> {
                val label = if (item.kind == "link") "Link: ${item.label}" else item.label
                val b = button(label + suffix) {}
                b.isEnabled = !item.disabled
                b.setOnClickListener {
                    if (item.kind == "button" && SENSITIVE.containsMatchIn(item.label) &&
                        pendingConfirm != item.label
                    ) {
                        pendingConfirm = item.label
                        b.text = "Tap again to confirm: ${item.label}"
                        say("Tap again to confirm: ${item.label}")
                        handler.postDelayed({
                            if (pendingConfirm == item.label) {
                                pendingConfirm = null
                                b.text = label + suffix
                            }
                        }, 6000)
                    } else {
                        pendingConfirm = null
                        jsClick(item.index)
                        say("Pressed ${item.label}.")
                        scanSoon(1200)
                    }
                }
                list.addView(b)
            }
        }
    }

    private fun addError(text: String) {
        list.addView(TextView(this).apply {
            this.text = "Error: $text"
            textSize = 14f
            setTextColor(Color.rgb(180, 0, 0))
        })
    }

    private fun showChoices(item: Item) {
        if (item.options.isEmpty()) {
            say("This dropdown has no choices.")
            return
        }
        val names = item.options.map { it.second.ifBlank { "(empty)" } }.toTypedArray()
        val checked = item.options.indexOfFirst { it.third }
        AlertDialog.Builder(this)
            .setTitle(item.label)
            .setSingleChoiceItems(names, checked) { dialog, which ->
                jsSelect(item.index, item.options[which].first)
                dialog.dismiss()
                say("Chose ${names[which]} for ${item.label}.")
                scanSoon(500)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ------------------------------------------------------------------
    // Real actions on the real HTML elements
    // ------------------------------------------------------------------

    private fun jsSet(i: Int, text: String) {
        web.evaluateJavascript(
            "(function(i,v){var e=window.__ah&&window.__ah[i];if(!e)return false;e.focus();" +
                "if(e.isContentEditable){e.textContent=v;}else{" +
                "var P=(e.tagName==='TEXTAREA')?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;" +
                "var d=Object.getOwnPropertyDescriptor(P,'value');" +
                "if(d&&d.set){d.set.call(e,v);}else{e.value=v;}}" +
                "e.dispatchEvent(new Event('input',{bubbles:true}));" +
                "e.dispatchEvent(new Event('change',{bubbles:true}));return true;})" +
                "($i,${JSONObject.quote(text)})",
            null
        )
    }

    private fun jsClick(i: Int) {
        web.evaluateJavascript(
            "(function(i){var e=window.__ah&&window.__ah[i];if(!e)return false;" +
                "try{e.scrollIntoView({block:'center'});}catch(x){}" +
                "if(e.focus)e.focus();" +
                "var ev=['pointerdown','mousedown','pointerup','mouseup'];" +
                "for(var k=0;k<ev.length;k++){try{e.dispatchEvent(new MouseEvent(ev[k]," +
                "{bubbles:true,cancelable:true,view:window}));}catch(x){}}" +
                "e.click();return true;})($i)",
            null
        )
    }

    private fun jsSelect(i: Int, value: String) {
        web.evaluateJavascript(
            "(function(i,v){var e=window.__ah&&window.__ah[i];if(!e)return false;e.value=v;" +
                "e.dispatchEvent(new Event('input',{bubbles:true}));" +
                "e.dispatchEvent(new Event('change',{bubbles:true}));return true;})" +
                "($i,${JSONObject.quote(value)})",
            null
        )
    }

    // ------------------------------------------------------------------
    // Password generation (SecureRandom, shown once, never stored)
    // ------------------------------------------------------------------

    private fun generatePassword() {
        if (passwordEdits.isEmpty()) {
            say("No password fields on this step. Go to the password step, then tap Refresh.")
            return
        }
        val pw = randomPassword()
        passwordEdits.forEach { it.setText(pw) }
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
