# Regras de otimização e R8 para a PureG Launcher
-keepattributes *Annotation*,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-dontwarn coil3.**
-dontwarn javax.annotation.**

# WorkManager (instanciação por reflexão a partir do manifest)
-keep class io.pureg.launcher.feature.wallpaper.data.WeatherSyncWorker { *; }

# AccessibilityService: instanciado pelo sistema via AndroidManifest, nunca ofuscar nem remover
-keep class io.pureg.launcher.feature.homebutton.PureGHomeAccessibilityService { *; }
-keep class io.pureg.launcher.feature.media.PureGMediaNotificationListener { *; }
-keep class io.pureg.launcher.feature.screensaver.PureGDreamService { *; }

# Simkl: OAuth2 Device Authorization + Sync (DTOs serializados/parseados por nome de campo)
-keep class io.pureg.launcher.feature.watchnext.SimklPinCode { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklDeviceAuthorization { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklCachedSnapshot { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklHttpResponse { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklHttpPost { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklPinAuthClient { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklParser { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklApiUrl { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklDiskCache { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklAuthError { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklAuthError$* { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklPinPollResult { *; }
-keep class io.pureg.launcher.feature.watchnext.SimklPinPollResult$* { *; }

# org.json: os parsers acedem a campos por nome em runtime
-keepclassmembers class org.json.** { *; }

# ZXing: geração de códigos QR (Simkl / Doação) protegida contra R8/minificação
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# Enums persistidos via .name / valueOf() em DataStore, hash ou rememberSaveable
-keep enum io.pureg.launcher.feature.apps.AppIconShape { *; }
-keep enum io.pureg.launcher.feature.apps.AppIconSize { *; }
-keep enum io.pureg.launcher.feature.apps.AppsViewMode { *; }
-keep enum io.pureg.launcher.feature.apps.AppsSortOrder { *; }
-keep enum io.pureg.launcher.feature.watchnext.SimklPlaybackTarget { *; }
-keep enum io.pureg.launcher.feature.personalmessage.PersonalMessageSource { *; }
-keep enum io.pureg.launcher.ui.navigation.SettingsSection { *; }
