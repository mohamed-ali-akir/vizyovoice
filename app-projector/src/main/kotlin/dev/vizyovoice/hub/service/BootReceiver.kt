package dev.vizyovoice.hub.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Starts the hub when the projector boots, so the phone works without touching the remote. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action in BOOT_ACTIONS) HubService.start(context)
    }

    private companion object {
        val BOOT_ACTIONS = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_LOCKED_BOOT_COMPLETED)
    }
}
