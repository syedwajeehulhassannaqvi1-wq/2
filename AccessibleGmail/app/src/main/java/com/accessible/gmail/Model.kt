package com.accessible.gmail

import android.view.accessibility.AccessibilityNodeInfo

enum class Kind { INFO, TEXT, CHECK, DROPDOWN, BUTTON }

/** One real control found on the Google signup page. */
class Control(
    val node: AccessibilityNodeInfo,
    val kind: Kind,
    val label: String,
    val value: String = "",
    val checked: Boolean = false,
    val password: Boolean = false,
    val error: String? = null,
    val guessed: Boolean = false
)
