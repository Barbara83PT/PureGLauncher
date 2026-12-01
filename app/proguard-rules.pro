# Regras de otimização e R8 para a PureG Launcher
-keepattributes *Annotation*,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-dontwarn coil3.**
-dontwarn javax.annotation.**
-keep class io.pureg.launcher.feature.wallpaper.data.WeatherSyncWorker { *; }
