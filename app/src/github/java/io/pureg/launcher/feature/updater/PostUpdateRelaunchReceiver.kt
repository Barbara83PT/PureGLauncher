package io.pureg.launcher.feature.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Recetor protegido do sistema (`MY_PACKAGE_REPLACED`) exclusivo do flavor `github`
 * que reabre automaticamente a PureG Launcher caso tenha acabado de concluir uma
 * auto-atualização iniciada pelo utilizador.
 */
class PostUpdateRelaunchReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        PostUpdateRelaunchStore.tryRelaunchIfPending(context)
    }
}
