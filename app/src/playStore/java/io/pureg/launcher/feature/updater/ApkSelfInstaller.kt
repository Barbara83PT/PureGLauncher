package io.pureg.launcher.feature.updater

import android.content.Context
import java.io.File

/**
 * Implementação inativa para o flavor `playStore` (sem permissões nem código de instalação externa).
 */
object ApkSelfInstaller {
    fun canRequestPackageInstalls(context: Context): Boolean = false
    fun openUnknownSourcesSettings(context: Context): Boolean = false
    fun verifyApkPackageMatches(context: Context, apkFile: File): Boolean = false
    suspend fun launchApkInstaller(context: Context, apkFile: File): Boolean = false
}
