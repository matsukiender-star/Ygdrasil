import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":app:shared"))
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)
    implementation(libs.pdfbox)
    implementation(libs.compose.materialIcons) // solo para la galería del kit en las capturas
    testImplementation(kotlin("test"))
}

compose.desktop {
    application {
        mainClass = "app.odin.desktop.MainKt"
        nativeDistributions {
            // Windows: instalador .exe. Linux: .deb y la carpeta de la app (AppImage), que el workflow empaqueta
            // como .AppImage y .tar.gz.
            targetFormats(TargetFormat.Exe, TargetFormat.Deb, TargetFormat.AppImage)
            packageName = "Ygdrasil"
            packageVersion = providers.gradleProperty("app.version").get()
            vendor = "MatsukiEnder"
            windows {
                iconFile.set(project.file("icons/ygdrasil.ico"))
                // Fijo para siempre: así cada instalador nuevo actualiza la instalación anterior.
                upgradeUuid = "70d0e858-9aab-4ed3-b6a2-7a7ecab7d419"
                perUserInstall = true
                dirChooser = true
                menu = true
                menuGroup = "Ygdrasil"
                shortcut = true
            }
            linux {
                iconFile.set(project.file("icons/ygdrasil.png"))
                shortcut = true
            }
            description = "Organizador de campañas de rol"
        }
    }
}

// Renderiza las pantallas a PNG sin ventana, para revisar la interfaz: gradle :app:desktop:snapshots
tasks.register<JavaExec>("snapshots") {
    group = "verification"
    mainClass.set("app.odin.desktop.SnapshotsKt")
    classpath = sourceSets["main"].runtimeClasspath
    args(layout.buildDirectory.dir("snapshots").get().asFile.absolutePath)
}
