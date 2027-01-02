package app.odin.core

actual fun nowMillis(): Long = System.currentTimeMillis()

actual fun sha256Hex(bytes: ByteArray): String =
    java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

actual fun today(): Long = java.time.LocalDate.now().toEpochDay()

actual fun epochDay(year: Int, month: Int, day: Int): Long? =
    runCatching { java.time.LocalDate.of(year, month, day).toEpochDay() }.getOrNull()

actual fun deflate(bytes: ByteArray): ByteArray =
    java.io.ByteArrayOutputStream().also { out -> java.util.zip.DeflaterOutputStream(out, java.util.zip.Deflater(9)).use { it.write(bytes) } }.toByteArray()

actual fun inflate(bytes: ByteArray, max: Int): ByteArray = try {
    java.util.zip.InflaterInputStream(bytes.inputStream()).use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            require(out.size() + n <= max) { "Es demasiado grande" }
            out.write(buffer, 0, n)
        }
        out.toByteArray()
    }
} catch (e: java.io.IOException) {
    throw IllegalArgumentException("No se pudo abrir", e)
}
