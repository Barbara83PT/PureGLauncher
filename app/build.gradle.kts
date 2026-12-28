import java.io.File
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val resolvedReleaseSigning: Properties? = run {
    val envStore = System.getenv("PURE_G_KEYSTORE")?.takeIf { it.isNotBlank() }
    val envStorePass = System.getenv("PURE_G_KEYSTORE_PASS")?.takeIf { it.isNotBlank() }
    val envAlias = System.getenv("PURE_G_KEY_ALIAS")?.takeIf { it.isNotBlank() }
    val envKeyPass = System.getenv("PURE_G_KEY_PASS")?.takeIf { it.isNotBlank() } ?: envStorePass

    if (envStore != null && envStorePass != null && envAlias != null && envKeyPass != null) {
        val envStoreFile = File(envStore).let {
            if (it.isAbsolute) it else rootProject.file(envStore)
        }
        if (envStoreFile.exists()) {
            return@run Properties().apply {
                setProperty("storeFile", envStoreFile.canonicalPath)
                setProperty("storePassword", envStorePass)
                setProperty("keyAlias", envAlias)
                setProperty("keyPassword", envKeyPass)
            }
        }
    }

    val candidates = listOfNotNull(
        System.getenv("PURE_G_SIGNING_PROPS")?.takeIf { it.isNotBlank() }?.let { path ->
            File(path).let { if (it.isAbsolute) it else rootProject.file(path) }
        },
        File(
            System.getProperty("user.home"),
            ".pureg-assinaturas/pureg-launcher/signing.properties",
        ),
        rootProject.file("signing.properties"),
    )
    val propsFile = candidates.firstOrNull { it.exists() } ?: return@run null
    val loaded = Properties().apply {
        propsFile.inputStream().use { load(it) }
    }
    val rawStore = loaded.getProperty("storeFile")?.trim().orEmpty()
    val storePassword = loaded.getProperty("storePassword")?.trim().orEmpty()
    val keyAlias = loaded.getProperty("keyAlias")?.trim().orEmpty()
    val keyPassword = loaded.getProperty("keyPassword")?.trim()?.ifEmpty { null } ?: storePassword
    if (rawStore.isEmpty() || storePassword.isEmpty() || keyAlias.isEmpty()) {
        return@run null
    }
    val rawFile = File(rawStore)
    val resolvedStore = if (rawFile.isAbsolute) {
        rawFile
    } else {
        File(propsFile.parentFile, rawStore)
    }
    if (!resolvedStore.exists()) {
        return@run null
    }
    Properties().apply {
        setProperty("storeFile", resolvedStore.canonicalPath)
        setProperty("storePassword", storePassword)
        setProperty("keyAlias", keyAlias)
        setProperty("keyPassword", keyPassword)
    }
}

android {
    namespace = "io.pureg.launcher"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.pureg.launcher"
        minSdk = 26
        targetSdk = 36
        versionCode = 21
        versionName = "1.0.0.21"
        // Rótulo por omissão (release): recurso localizado; Debug sobrepõe com texto fixo.
        manifestPlaceholders["appLabel"] = "@string/app_name"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val officialWidgetCertSha256 = (
            System.getenv("PUREG_WIDGET_CERT_SHA256")?.takeIf { it.isNotBlank() }
                ?: "9b0e8fd9e0d158232584200b66a6d8498e605968112e2d3472e0269adc323263"
            ).replace("\"", "")
        buildConfigField(
            "String",
            "OFFICIAL_WIDGET_CERT_SHA256",
            "\"$officialWidgetCertSha256\"",
        )

        buildConfigField("boolean", "HAS_DEBLOAT_MODULE", "false")

        val localProps = Properties().apply {
            val f = rootProject.file("local.properties")
            if (f.exists()) f.inputStream().use { load(it) }
        }
        val simklClientId = (
            System.getenv("PURE_G_SIMKL_CLIENT_ID")?.takeIf { it.isNotBlank() }
                ?: (project.findProperty("PURE_G_SIMKL_CLIENT_ID") as? String)?.takeIf { it.isNotBlank() }
                ?: localProps.getProperty("PURE_G_SIMKL_CLIENT_ID")?.takeIf { it.isNotBlank() }
                ?: "96abf384b5e59a970399d4bb4e6e5f7a201983b21731fd5f021df646275a4c8d"
            ).replace("\"", "")
        buildConfigField("String", "SIMKL_CLIENT_ID", "\"$simklClientId\"")
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            val cleanYourTvRepo = (
                System.getenv("PUREG_CLEAN_DEBLOAT_UPDATE_REPO")
                    ?: System.getenv("CLEANYOURTV_UPDATE_REPO")
                    ?: "Barbara83PT/PureGCleanDebloat"
                ).replace("\"", "")
            val updateRepo = (System.getenv("PUREG_UPDATE_REPO") ?: "Barbara83PT/PureGLauncher")
                .replace("\"", "")
            buildConfigField("String", "EDITION_NAME", "\"github\"")
            buildConfigField("boolean", "ENABLE_GITHUB_UPDATER", "true")
            buildConfigField("boolean", "ENABLE_COMPANION_BRIDGE", "true")
            buildConfigField("boolean", "ENABLE_DEV_LAB", "true")
            buildConfigField(
                "String",
                "CLEANYOURTV_RELEASES_URL",
                "\"https://github.com/$cleanYourTvRepo/releases\"",
            )
            buildConfigField("String", "GITHUB_UPDATE_REPO", "\"$updateRepo\"")
        }
    }

    if (resolvedReleaseSigning != null) {
        signingConfigs {
            create("release") {
                storeFile = File(resolvedReleaseSigning.getProperty("storeFile"))
                storePassword = resolvedReleaseSigning.getProperty("storePassword")
                keyAlias = resolvedReleaseSigning.getProperty("keyAlias")
                keyPassword = resolvedReleaseSigning.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            // Rótulo visível só em Debug (release mantém @string/app_name intacto).
            manifestPlaceholders["appLabel"] = "PureG Debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (resolvedReleaseSigning != null) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    androidResources {
        // Todos os 43 idiomas reais do projeto (values + 42 values-*) incluídos sem filtragem restritiva
        localeFilters += listOf(
            "en", "ar", "b+es+419", "bn-rBD", "cs-rCZ", "da-rDK", "de-rDE", "el-rGR",
            "es-rES", "fa-rIR", "fi-rFI", "fr-rCA", "fr-rFR", "hi-rIN", "hu-rHU", "id-rID",
            "it-rIT", "he-rIL", "ja-rJP", "kn-rIN", "ko-rKR", "ml-rIN", "mr-rIN", "ms-rMY",
            "nb-rNO", "nl-rNL", "pa-rIN", "pl-rPL", "pt-rBR", "pt-rPT", "ro-rRO", "ru-rRU",
            "sk-rSK", "sv-rSE", "ta-rIN", "te-rIN", "th-rTH", "tr-rTR", "uk-rUA", "vi-rVN",
            "zh-rCN", "zh-rHK", "zh-rTW",
        )
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material.icons.core)

    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.tvprovider)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.exifinterface)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // QR Code do fluxo Simkl (apenas o escritor, sem leitor de câmara)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

gradle.taskGraph.whenReady {
    val requestingReleaseBuild = allTasks.any { task ->
        task.project == project &&
            task.name.endsWith("Release") &&
            (
                task.name.startsWith("assemble") ||
                    task.name.startsWith("bundle") ||
                    task.name.startsWith("package")
                )
    }
    if (requestingReleaseBuild && resolvedReleaseSigning == null) {
        throw GradleException(
            "Assinatura Release em falta: configura PURE_G_KEYSTORE/PURE_G_KEYSTORE_PASS/PURE_G_KEY_ALIAS " +
                "ou signing.properties antes de compilar variantes Release.",
        )
    }
}

tasks.register<Exec>("checkI18nParity") {
    group = "verification"
    description = "Verifica a paridade de chaves e formatos XML em todos os idiomas."
    commandLine("python3", rootProject.file("tools/i18n_sync.py").absolutePath, "--check")
}

tasks.register<Exec>("syncAndroidTvLocales") {
    group = "localization"
    description = "Gera e sincroniza os ficheiros strings.xml para todos os locales oficiais Android TV."
    commandLine("python3", rootProject.file("tools/i18n_sync.py").absolutePath, "--scaffold-all")
}
