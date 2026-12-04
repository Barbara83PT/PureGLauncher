package io.pureg.launcher.feature.updater

import android.content.Context
import java.io.File

/**
 * Implementação inativa para o flavor `playStore`: não declara `REQUEST_INSTALL_PACKAGES`
 * nem inclui qualquer código de instalação de APK.
 */
object ApkSelfInstaller {
    fun canRequestPackageInstalls(context: Context): Boolean = false
    fun openUnknownSourcesSettings(context: Context): Boolean = false
    fun verifyApkPackageMatches(context: Context, apkFile: File): Boolean = false
    suspend fun launchApkInstaller(context: Context, apkFile: File): Boolean = false
}
