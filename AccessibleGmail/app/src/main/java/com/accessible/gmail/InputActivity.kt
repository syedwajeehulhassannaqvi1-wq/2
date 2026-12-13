package com.accessible.gmail

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * A small real dialog with a normal keyboard. The helper panel is a floating window,
 * and Android does not allow a keyboard there, so typing happens here.
 * Press OK (or Done on the keyboard) to send the text to the real page.
 */
class InputActivity : Activity() {

    companion object {
        const val EXTRA_LABEL = "label"
        const val EXTRA_VALUE = "value"
        const val EXTRA_PASSWORD = "password"

        /** Receives the typed text, or null if cancelled. Never persisted. */
        var onDone: ((String?) -> Unit)? = null
    }

    private var delivered = false

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setFinishOnTouchOutside(false)

        val label = intent.getStringExtra(EXTRA_LABEL) ?: "Text"
        val value = intent.getStringExtra(EXTRA_VALUE) ?: ""
        val password = intent.getBooleanExtra(EXTRA_PASSWORD, false)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(12))
        }

        layout.addView(TextView(this).apply {
            text = if (password) "$label (password)" else label
            textSize = 18f
            setTextColor(Color.BLACK)
        })

        val edit = EditText(this).apply {
            hint = label
            textSize = 20f
            setSingleLine(true)
            setTextColor(Color.BLACK)
            inputType = if (password) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT
            }
            imeOptions = EditorInfo.IME_ACTION_DONE
            setText(value)
            setSelection(text.length)
            setOnEditorActionListener { v, _, _ ->
                finishWith(v.text.toString())
                true
            }
        }
        layout.addView(edit)

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(
            Button(this).apply {
                text = "OK"
                setOnClickListener { finishWith(edit.text.toString()) }
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        buttons.addView(
            Button(this).apply {
                text = "Cancel"
                setOnClickListener { finishWith(null) }
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        layout.addView(buttons)

        setContentView(layout)
        edit.requestFocus()
    }

    private fun finishWith(text: String?) {
        if (delivered) return
        delivered = true
        val cb = onDone
        onDone = null
        finish()
        cb?.invoke(text)
    }

    override fun onDestroy() {
        if (!delivered) {
            delivered = true
            val cb = onDone
            onDone = null
            cb?.invoke(null)
        }
        super.onDestroy()
    }
}
