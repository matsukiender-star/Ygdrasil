package app.odin.desktop

import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Enlaces `ygdrasil://`. Si la app ya está abierta, la segunda copia le pasa el enlace y se cierra: la primera escucha solo en
 * esta computadora y pide la clave que dejó en [file].
 */
class LinkOpener(private val file: File, private val onLink: (String) -> Unit) {
    private val server = ServerSocket(0, 4, InetAddress.getLoopbackAddress())
    private val key = java.util.UUID.randomUUID().toString()

    init {
        file.parentFile?.mkdirs()
        file.writeText("${server.localPort}\n$key")
        runCatching { java.nio.file.Files.setPosixFilePermissions(file.toPath(), java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")) }
        thread(isDaemon = true, name = "enlaces") {
            while (!server.isClosed) runCatching {
                server.accept().use { s ->
                    s.soTimeout = 2000
                    val lines = s.getInputStream().bufferedReader()
                    if (lines.readLine() == key) lines.readLine()?.take(300)?.let { onLink(it); s.getOutputStream().write("ok\n".toByteArray()) }
                }
            }
        }
    }

    fun stop() { server.close(); if (runCatching { file.readText().endsWith(key) }.getOrDefault(false)) file.delete() }

    companion object {
        /** Le pasa [link] a la app que ya está abierta. false si no hay ninguna. */
        fun send(file: File, link: String): Boolean = runCatching {
            val (port, key) = file.readLines()
            Socket(InetAddress.getLoopbackAddress(), port.toInt()).use { s ->
                s.soTimeout = 2000
                s.getOutputStream().write("$key\n$link\n".toByteArray())
                s.getInputStream().bufferedReader().readLine() == "ok"
            }
        }.getOrDefault(false)

        /** Apunta `ygdrasil://` a esta app para el usuario actual. Devuelve null si quedó, o por qué no. */
        fun register(): String? {
            val app = System.getenv("APPIMAGE")?.takeIf { it.isNotBlank() } ?: System.getProperty("jpackage.app-path")?.takeIf { it.isNotBlank() }
                ?: return "esta copia no está instalada (se abrió desde Gradle)"
            return runCatching {
                if (System.getProperty("os.name").startsWith("Windows")) {
                    val root = "HKCU\\Software\\Classes\\ygdrasil"
                    run("reg", "add", root, "/ve", "/d", "URL:Ygdrasil", "/f"); run("reg", "add", root, "/v", "URL Protocol", "/d", "", "/f")
                    run("reg", "add", "$root\\shell\\open\\command", "/ve", "/d", "\"$app\" \"%1\"", "/f")
                } else {
                    val dir = File(System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() } ?: (System.getProperty("user.home") + "/.local/share"), "applications").apply { mkdirs() }
                    File(dir, DESKTOP).writeText(desktopEntry(app))
                    run("xdg-mime", "default", DESKTOP, "x-scheme-handler/ygdrasil")
                }
            }.exceptionOrNull()?.let { it.message ?: "el sistema no lo dejó" }
        }

        private const val DESKTOP = "ygdrasil-enlaces.desktop"

        internal fun desktopEntry(app: String): String {
            val exec = "\"" + app.replace(Regex("[\"`$\\\\]")) { "\\" + it.value }.replace("%", "%%") + "\""
            return "[Desktop Entry]\nType=Application\nName=Ygdrasil (enlaces)\nExec=$exec %u\nNoDisplay=true\nMimeType=x-scheme-handler/ygdrasil;\n"
        }

        private fun run(vararg cmd: String) {
            val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText()
            if (p.waitFor() != 0) error(out.trim().take(200).ifBlank { "falló ${cmd[0]}" })
        }
    }
}
