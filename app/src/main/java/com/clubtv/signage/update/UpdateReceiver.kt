package com.clubtv.signage.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.clubtv.signage.MainActivity

/**
 * Receives the installer's answer (SPEC 11). When Android wants a confirmation on screen (typically the first
 * self-update after an adb install), its dialog is shown so it can be accepted with the remote.
 * After an update, [Intent.ACTION_MY_PACKAGE_REPLACED] brings the signage back on screen.
 */
class UpdateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_STATUS -> onStatus(context, intent)
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Updater.record(context, "mise à jour installée (version ${Updater.installedVersion(context)})")
                context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    private fun onStatus(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                Updater.record(context, "confirmation demandée à l’écran")
                confirm?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.record(context, "mise à jour installée")
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                Updater.record(context, "installation refusée ($status) $message".trim())
            }
        }
    }

    companion object {
        const val ACTION_STATUS = "com.clubtv.signage.UPDATE_STATUS"
    }
}
