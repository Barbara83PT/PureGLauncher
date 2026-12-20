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

# --- Auditoria R8 v0.0.37 (Fases 2-4C) ---
# Classes novas verificadas como seguras para ofuscação (sem reflexão por nome de classe,
# sem serialização refletiva, sem acesso a campos por nome): BoundedHttpReader,
# SimklClient, TmdbEnrichmentClient, ProfilePinPolicy, WidgetLayoutPolicy,
# GlobalSearchEngine, LauncherPreferences e os diálogos/modais Compose novos
# (ProfilesParentalDialog, NotificationsCenterDialog). Os enums persistem valores via
# `storedValue` explícito (não `name`/`valueOf`), pelo que a ofuscação não quebra
# preferências guardadas. Entry-points do sistema já cobertos acima (MainActivity via
# manifesto, WeatherSyncWorker WorkManager, serviços BIND_*).
# JSON tratado por nome de campo apenas via org.json (coberto por -keepclassmembers).
