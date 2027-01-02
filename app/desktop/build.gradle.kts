import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.io.File
import java.net.URI
import java.security.MessageDigest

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
    implementation(libs.kcef)
    implementation(platform(libs.ktor.bom)) // una sola versión de Ktor para el MCP y para KCEF
    implementation(libs.mcp.server) // servidor MCP local (MIT)
    implementation(libs.ktor.server.cio) // Apache-2.0
    implementation(libs.mp3spi) // MP3 para los sonidos (LGPL)
    implementation(libs.jorbis) // OGG para los sonidos (LGPL)
    implementation(libs.qrcodegen) // códigos QR (MIT)
    implementation(libs.compose.materialIcons) // solo para la galería del kit en las capturas
    testImplementation(kotlin("test"))
    testImplementation(compose.desktop.uiTestJUnit4) // pruebas de pantalla (runComposeUiTest)
}

private data class JcefTarget(
    val composeDir: String,
    val archiveName: String,
    val sha512: String,
    val isLinux: Boolean,
)

private val jbrJcefVersion = libs.versions.jbrJcef.get()

private val jcefTargets = mapOf(
    "linux-x64" to JcefTarget(
        composeDir = "linux-x64",
        archiveName = "jbr_jcef-25.0.4.1-linux-x64-b635.79.tar.gz",
        sha512 = "b85de554ec25d6e87b306ad6eb6027e705049d3e6b2264da2b7778276c971f926d1b0a1064197a363beea43f51cf70e247ae74d4c9b481f628e35306dbaf48b4",
        isLinux = true,
    ),
    "windows-x64" to JcefTarget(
        composeDir = "windows-x64",
        archiveName = "jbr_jcef-25.0.4.1-windows-x64-b635.79.tar.gz",
        sha512 = "82b744c103bcb40f45d428fd4b6cb7038402c65fb68b44a2bfc08fca3b323adcffd44a37defdfaa89902bd27db03b557028b680ad031e2c4474c80f8c07834bd",
        isLinux = false,
    ),
)

private fun currentJcefKey(): String? {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val arch = System.getProperty("os.arch").orEmpty().lowercase()
    val isX64 = arch == "amd64" || arch == "x86_64"
    return when {
        os.startsWith("linux") && isX64 -> "linux-x64"
        os.startsWith("windows") && isX64 -> "windows-x64"
        else -> null
    }
}

private fun sha512Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-512")
    file.inputStream().buffered().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

private val jcefResourcesRoot = layout.buildDirectory.dir("jcef-resources")
private val jcefCacheDir = layout.buildDirectory.dir("jcef-cache")
private val jcefWorkDir = layout.buildDirectory.dir("jcef-work")

// Descarga una sola vez el bundle JBR+JCEF de la plataforma actual, verifica su SHA-512
// y lo acomoda igual que TarGzExtractor.move de KCEF 2025.03.23 dentro de appResourcesRootDir.
val prepareJcefBundle = tasks.register("prepareJcefBundle") {
    group = "build"
    description = "Descarga y acomoda el bundle de Chromium (JBR+JCEF) dentro de los recursos de escritorio."

    val targetKey = providers.gradleProperty("jcef.target")
        .orElse(provider { currentJcefKey().orEmpty() })
    val localDirProp = providers.gradleProperty("jcef.localDir")
        .orElse(providers.environmentVariable("YGDRASIL_JCEF_LOCAL_DIR"))
        .orElse("")

    inputs.property("jbrJcefVersion", jbrJcefVersion)
    inputs.property("targetKey", targetKey)
    inputs.property("localDir", localDirProp)
    inputs.property("expectedSha512", targetKey.map { jcefTargets[it]?.sha512.orEmpty() })
    outputs.dir(jcefResourcesRoot)

    doLast {
        val key = targetKey.get()
        val target = jcefTargets[key]
        if (target == null) {
            logger.lifecycle("prepareJcefBundle: plataforma '$key' sin bundle configurado; se omite.")
            return@doLast
        }

        val destDir = jcefResourcesRoot.get().asFile.resolve("${target.composeDir}/navegador")
        val lockFile = destDir.resolve("install.lock")
        val localDir = localDirProp.get().takeIf { it.isNotBlank() }?.let { File(it) }

        if (localDir != null) {
            require(localDir.isDirectory) { "jcef.localDir no existe o no es carpeta: ${localDir.absolutePath}" }
            destDir.deleteRecursively()
            destDir.mkdirs()
            if (target.isLinux) {
                val proc = ProcessBuilder("cp", "-a", "${localDir.absolutePath}/.", destDir.absolutePath)
                    .inheritIO()
                    .start()
                check(proc.waitFor() == 0) { "Falló cp -a desde ${localDir.absolutePath}" }
                destDir.resolve("jcef_helper").takeIf { it.exists() }?.setExecutable(true, false)
                destDir.resolve("chrome-sandbox").takeIf { it.exists() }?.setExecutable(true, false)
            } else {
                localDir.copyRecursively(destDir, overwrite = true)
            }
            lockFile.writeText("$jbrJcefVersion\n")
            logger.lifecycle("prepareJcefBundle: copiado desde carpeta local ${localDir.absolutePath} -> ${destDir.absolutePath}")
            return@doLast
        }

        val cacheDir = jcefCacheDir.get().asFile.apply { mkdirs() }
        val archiveFile = cacheDir.resolve(target.archiveName)
        val url = "https://cache-redirector.jetbrains.com/intellij-jbr/${target.archiveName}"

        if (archiveFile.isFile) {
            val existingHash = sha512Hex(archiveFile)
            if (!existingHash.equals(target.sha512, ignoreCase = true)) {
                logger.warn("prepareJcefBundle: hash SHA-512 inválido en caché; se borra ${archiveFile.name}")
                archiveFile.delete()
            }
        }

        if (!archiveFile.isFile) {
            logger.lifecycle("prepareJcefBundle: descargando $url")
            val tmpFile = cacheDir.resolve("${target.archiveName}.part")
            tmpFile.delete()
            URI(url).toURL().openStream().buffered().use { input ->
                tmpFile.outputStream().buffered().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            val downloadedHash = sha512Hex(tmpFile)
            if (!downloadedHash.equals(target.sha512, ignoreCase = true)) {
                tmpFile.delete()
                error(
                    "SHA-512 no coincide para ${target.archiveName}.\n" +
                        "  Esperado: ${target.sha512}\n" +
                        "  Obtenido: $downloadedHash"
                )
            }
            check(tmpFile.renameTo(archiveFile)) { "No se pudo mover ${tmpFile.name} a ${archiveFile.name}" }
        }

        val workDir = jcefWorkDir.get().asFile
        workDir.deleteRecursively()
        workDir.mkdirs()

        val tarProc = ProcessBuilder("tar", "-xzf", archiveFile.absolutePath, "-C", workDir.absolutePath)
            .inheritIO()
            .start()
        check(tarProc.waitFor() == 0) { "Falló tar -xzf sobre ${archiveFile.absolutePath}" }

        val rootDir = workDir.listFiles()?.firstOrNull { it.isDirectory && it.resolve("lib").isDirectory }
            ?: error("No se encontró subcarpeta con lib/ dentro de ${archiveFile.name}")
        val libDir = rootDir.resolve("lib")

        destDir.deleteRecursively()
        destDir.mkdirs()

        if (target.isLinux) {
            // Igual que TarGzExtractor.linuxMove de KCEF, pero preservando enlaces simbólicos y bits +x.
            val cpLib = ProcessBuilder("cp", "-a", "${libDir.absolutePath}/.", destDir.absolutePath)
                .inheritIO()
                .start()
            check(cpLib.waitFor() == 0) { "Falló cp -a de lib/ hacia ${destDir.absolutePath}" }
            // Algunos archivos de JBR (como server/classes.jsa) vienen sin permiso de escritura para el dueño,
            // lo que hace fallar a prepareAppResources al volver a sincronizar.
            ProcessBuilder("chmod", "-R", "u+w", destDir.absolutePath).inheritIO().start().waitFor()
            destDir.resolve("jcef_helper").takeIf { it.exists() }?.setExecutable(true, false)
            destDir.resolve("chrome-sandbox").takeIf { it.exists() }?.setExecutable(true, false)
        } else {
            // Igual que TarGzExtractor.winMove de KCEF: lib/ y luego bin/ juntos en navegador/.
            libDir.copyRecursively(destDir, overwrite = true)
            val binDir = rootDir.resolve("bin")
            if (binDir.isDirectory) {
                binDir.copyRecursively(destDir, overwrite = true)
            }
        }

        lockFile.writeText("$jbrJcefVersion\n")
        workDir.deleteRecursively()
        logger.lifecycle("prepareJcefBundle: listo en ${destDir.absolutePath}")
    }
}

compose.desktop {
    application {
        mainClass = "app.odin.desktop.MainKt"
        // Chromium (KCEF) entra a partes de AWT que Java cierra; sin esto se cuelga sin avisar.
        jvmArgs("--add-opens", "java.desktop/sun.awt=ALL-UNNAMED", "--add-opens", "java.desktop/java.awt.peer=ALL-UNNAMED", "--add-opens", "java.desktop/sun.awt.X11=ALL-UNNAMED")
        nativeDistributions {
            appResourcesRootDir.set(jcefResourcesRoot)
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

tasks.matching { it.name == "prepareAppResources" }.configureEach {
    dependsOn(prepareJcefBundle)
    doLast {
        // Asegura permiso de ejecución en los binarios de Chromium después de Sync.
        if (System.getProperty("os.name").orEmpty().startsWith("Linux")) {
            val outDir = layout.buildDirectory.dir("compose/tmp/prepareAppResources/navegador").get().asFile
            outDir.resolve("jcef_helper").takeIf { it.exists() }?.setExecutable(true, false)
            outDir.resolve("chrome-sandbox").takeIf { it.exists() }?.setExecutable(true, false)
        }
    }
}

tasks.matching { it.name == "packageAppImage" }.configureEach {
    doLast {
        // jpackage en Linux copia los recursos sin conservar +x en jcef_helper; lo restauramos aquí.
        if (System.getProperty("os.name").orEmpty().startsWith("Linux")) {
            val resDir = layout.buildDirectory.dir("compose/binaries/main/app/Ygdrasil/lib/app/resources/navegador").get().asFile
            resDir.resolve("jcef_helper").takeIf { it.exists() }?.setExecutable(true, false)
            resDir.resolve("chrome-sandbox").takeIf { it.exists() }?.setExecutable(true, false)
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

// Pruebas de pantalla: con -Pygd.shots=<carpeta> guardan sus capturas ahí, para revisarlas a ojo.
// Novedades: la nota de esta versión va dentro de la app (sale al abrir tras actualizar, aunque no haya internet).
tasks.named<ProcessResources>("processResources") {
    val v = providers.gradleProperty("app.version").get()
    // Una versión de prueba trae su nota en v$v-pre.md, hasta que exista la de la final.
    from(listOf("v$v", "v$v-pre").map { rootProject.file("notas/$it.md") }.first { it.exists() }) { rename { "novedades.md" } }
}

tasks.withType<Test>().configureEach {
    providers.gradleProperty("ygd.shots").orNull?.let { systemProperty("ygd.shots", it) }
}
