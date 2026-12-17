package app.odin.core

import kotlin.random.Random

/** Ids cortos y legibles en los archivos JSON. */
fun newId(prefix: String): String {
    val chars = "abcdefghijkmnpqrstuvwxyz23456789"
    return prefix + "_" + (1..10).map { chars[Random.nextInt(chars.length)] }.joinToString("")
}

/** Generador con semilla (mulberry32): la misma semilla da siempre la misma secuencia. */
class SeededRandom(seed: Int) {
    private var state = seed

    fun nextInt(): Int {
        state += 0x6D2B79F5
        var t = state
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        return t xor (t ushr 14)
    }

    fun nextDouble(): Double = (nextInt().toLong() and 0xFFFFFFFFL) / 4294967296.0

    fun int(min: Int, max: Int): Int = min + (nextDouble() * (max - min + 1)).toInt()

    fun <T> pick(items: List<T>): T = items[(nextDouble() * items.size).toInt().coerceIn(0, items.lastIndex)]

    fun chance(p: Double): Boolean = nextDouble() < p
}

fun newSeed(): Int = Random.nextInt()
