package app.odin.desktop

import app.odin.core.agent.SecretStore
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.TimeUnit

/**
 * Las llaves de los servicios de IA. En Linux van al llavero del sistema (`secret-tool`, de libsecret); si no hay,
 * a un archivo que solo puede leer su dueño. En Windows, a ese archivo pero cifradas con la cuenta (DPAPI).
 * La llave pasa siempre por la entrada del programa, nunca por sus argumentos, que cualquiera puede ver.
 */
class DesktopSecrets(
    private val file: File = File(System.getProperty("user.home"), if (WINDOWS) "AppData/Roaming/Ygdrasil/llaves.json" else ".local/share/Ygdrasil/llaves.json"),
    private val tool: String? = "secret-tool".takeUnless { WINDOWS },
) : SecretStore {
    private val attrs = listOf("app", "ygdrasil", "id")

    override fun get(id: String): String? {
        if (tool != null) run(listOf(tool, "lookup") + attrs + id)?.takeIf { it.isNotEmpty() }?.let { return it }
        val saved = read()[id] ?: return null
        return if (WINDOWS) run(powershell(UNPROTECT), saved)?.trim()?.takeIf { it.isNotEmpty() } else saved
    }

    override fun set(id: String, value: String?): String {
        if (value == null) {
            if (tool != null) run(listOf(tool, "clear") + attrs + id)
            if (id in read()) write(read() - id)
            return "ningún lado"
        }
        if (tool != null && run(listOf(tool, "store", "--label=Ygdrasil: servicio de IA") + attrs + id, value) != null && get(id) == value) {
            if (id in read()) write(read() - id) // que no quede una copia vieja en el archivo
            return "el llavero del sistema"
        }
        val stored = if (WINDOWS) run(powershell(PROTECT), value)?.trim()?.takeIf { it.isNotEmpty() } ?: error("Windows no pudo cifrarla") else value
        write(read() + (id to stored))
        return if (WINDOWS) "un archivo cifrado con su cuenta de Windows" else "un archivo que solo lee su usuario (no hay llavero del sistema)"
    }

    private fun read(): Map<String, String> = runCatching { Json.decodeFromString<Map<String, String>>(file.readText()) }.getOrDefault(emptyMap())

    private fun write(m: Map<String, String>) {
        file.parentFile.mkdirs()
        val tmp = File(file.path + ".tmp").toPath()
        Files.deleteIfExists(tmp)
        // El permiso va desde que nace: si se pusiera después, habría un momento en que otro usuario la lee.
        if (WINDOWS) Files.createFile(tmp) else Files.createFile(tmp, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
        Files.writeString(tmp, Json.encodeToString(m))
        Files.move(tmp, file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
    }

    /** Lo que escribió el programa, o null si falló, no existe o no contestó. */
    private fun run(cmd: List<String>, input: String? = null): String? = runCatching {
        val p = ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        p.outputStream.use { if (input != null) it.write(input.toByteArray()) }
        // El llavero puede pedir su contraseña en una ventana: se le da tiempo a la persona.
        val out = java.util.concurrent.CompletableFuture.supplyAsync { p.inputStream.readBytes().decodeToString() }
        if (!p.waitFor(60, TimeUnit.SECONDS)) { p.destroyForcibly(); return null }
        out.get(5, TimeUnit.SECONDS).takeIf { p.exitValue() == 0 }
    }.getOrNull()

    private fun powershell(script: String) = listOf("powershell", "-NoProfile", "-NonInteractive", "-Command", script)

    private companion object {
        val WINDOWS = System.getProperty("os.name").orEmpty().startsWith("Windows")
        const val PROTECT = "\$t=[Console]::In.ReadToEnd(); ConvertTo-SecureString \$t -AsPlainText -Force | ConvertFrom-SecureString"
        const val UNPROTECT = "\$t=[Console]::In.ReadToEnd().Trim(); \$s=ConvertTo-SecureString \$t; [Console]::Out.Write((New-Object System.Net.NetworkCredential('',\$s)).Password)"
    }
}
