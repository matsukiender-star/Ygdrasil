package app.odin.core

actual fun nowMillis(): Long = System.currentTimeMillis()

actual fun sha256Hex(bytes: ByteArray): String =
    java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

actual fun today(): Long = java.time.LocalDate.now().toEpochDay()

actual fun epochDay(year: Int, month: Int, day: Int): Long? =
    runCatching { java.time.LocalDate.of(year, month, day).toEpochDay() }.getOrNull()
