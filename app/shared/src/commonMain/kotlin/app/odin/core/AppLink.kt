package app.odin.core

/** Enlace a algo de una campaña: `ygdrasil://campana/<id>/ficha/<id>`. Sirve en Obsidian, en un correo o en otra página. */
data class AppLink(val campaignId: String, val kind: Kind? = null, val id: String = "") {
    enum class Kind(val word: String) { ENTRY("ficha"), PAGE("pagina"), SESSION("sesion"), MAP("mapa") }

    override fun toString() = "$SCHEME://campana/$campaignId" + if (kind == null) "" else "/${kind.word}/$id"

    companion object {
        const val SCHEME = "ygdrasil"
        private val shape = Regex("^ygdrasil://campana/([A-Za-z0-9_-]{1,64})(?:/([a-z]+)/([A-Za-z0-9_-]{1,64}))?/?$")

        /** null si [text] no es un enlace de Ygdrasil bien escrito. */
        fun parse(text: String): AppLink? {
            val m = shape.matchEntire(text.trim()) ?: return null
            if (m.groupValues[2].isEmpty()) return AppLink(m.groupValues[1])
            val kind = Kind.entries.firstOrNull { it.word == m.groupValues[2] } ?: return null
            return AppLink(m.groupValues[1], kind, m.groupValues[3])
        }
    }
}
