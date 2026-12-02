package com.taha.himaya.guard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.taha.himaya.util.Prefs

/** Restarts the camera/mic guard after a reboot, but only if the user left it on. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!Prefs(context).guardEnabled) return
        runCatching { CameraMicGuardService.start(context) }
    }
}
