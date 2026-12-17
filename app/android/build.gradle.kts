plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

val appVersion = providers.gradleProperty("app.version").get()

android {
    namespace = "app.odin.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.ygdrasil"
        minSdk = 26
        targetSdk = 36
        versionName = appVersion
        // 0.0.2 -> 2, 1.2.3 -> 10203
        versionCode = appVersion.split(".").map { it.toInt() }.fold(0) { acc, n -> acc * 100 + n }.coerceAtLeast(1)
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // La llave de firma solo existe en los secretos de GitHub (ver README). Sin ella el APK se firma con la llave
    // de depuración, que sirve para probar pero no deja actualizar encima de otra instalación.
    val keystore = System.getenv("ANDROID_KEYSTORE_PATH")?.takeIf { it.isNotBlank() && file(it).exists() }
    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (keystore != null) "release" else "debug")
        }
    }
}

dependencies {
    implementation(project(":app:shared"))
    implementation(libs.androidx.activityCompose)
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.kotlinx.coroutinesCore)
}
