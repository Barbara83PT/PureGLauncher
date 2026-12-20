package io.pureg.launcher.feature.apps

import androidx.compose.runtime.Immutable

/**
 * Metadados em bruto recolhidos do [android.content.pm.PackageManager].
 * Não guarda instâncias de Drawable nem Bitmap para manter o consumo de RAM mínimo.
 */
@Immutable
data class RawInstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val installerPackageName: String?,
    val hasLeanbackLauncher: Boolean,
    val hasTvBanner: Boolean,
    val isSystemApp: Boolean,
    val appCategoryHint: Int = -1,
    val requestsWriteEpgData: Boolean = false,
)

/**
 * Aplicação classificada e enriquecida com estado de favoritos, ocultação, categoria e uso.
 */
@Immutable
data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val installerPackageName: String?,
    val hasLeanbackLauncher: Boolean,
    val hasTvBanner: Boolean,
    val isSystemApp: Boolean,
    val category: AppCategory,
    val isFavorite: Boolean,
    val isHidden: Boolean,
    val functionalCategory: AppFunctionalCategory = AppFunctionalCategory.TOOLS,
    val launchCount: Int = 0,
    val appCategoryHint: Int = -1,
    val requestsWriteEpgData: Boolean = false,
)
