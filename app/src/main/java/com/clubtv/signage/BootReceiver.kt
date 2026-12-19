package com.clubtv.signage

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Start on boot (SPEC 8): when the box has started, the signage opens by itself. This replaces kiosk mode, which the
 * Q20 refuses: its Google TV launcher keeps the Home key and the start-up whatever the home-app setting says.
 *
 * Opening a screen from the background needs the "display over other apps" permission (SYSTEM_ALERT_WINDOW), granted
 * once over adb during setup (user guide), the same one that brings the app back after an update.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
