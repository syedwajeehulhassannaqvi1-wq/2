package com.accessible.gmail

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Receives the two notification buttons: show or hide the accessible window. */
class ControlReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_SHOW = "com.accessible.gmail.SHOW"
        const val ACTION_HIDE = "com.accessible.gmail.HIDE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val svc = GmailAccessibilityService.instance ?: return
        when (intent.action) {
            ACTION_SHOW -> svc.showWindow()
            ACTION_HIDE -> svc.hideWindow()
        }
    }
}
