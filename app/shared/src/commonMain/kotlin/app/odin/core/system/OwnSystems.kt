package app.odin.core.system

/**
 * Plantilla universal: lo mínimo para jugar cualquier cosa. El DM la cambia desde la app con [SystemDraft] y su copia se
 * guarda con la campaña.
 */
internal const val UNIVERSAL_JSON = """
{
  "id": "universal", "nombre": "Universal (se arma a mano)", "fuente": "Ygdrasil", "licencia": "GPL-3.0", "autor": "Ygdrasil",
  "vocabulario": { "hp": { "nombre": "Vida", "corto": "Vida" }, "ac": { "nombre": "Defensa", "corto": "Def." }, "abilities": { "nombre": "Atributos" }, "skills": { "nombre": "Habilidades" }, "initiative": { "nombre": "Iniciativa" }, "speed": { "nombre": "Velocidad" }, "level": { "nombre": "Nivel" }, "saves": { "nombre": "Salvaciones" }, "conditions": { "nombre": "Estados" }, "traits": { "nombre": "Rasgos" }, "cr": { "nombre": "Amenaza", "corto": "Amenaza" }, "xp": { "nombre": "Experiencia", "corto": "EXP" }, "hp_temp": { "nombre": "Vida temporal", "corto": "Temp." } },
  "atributos": [
    { "id": "cuerpo", "nombre": "Cuerpo", "corto": "Cuerpo", "inicial": 2 }, { "id": "agilidad", "nombre": "Agilidad", "corto": "Agilidad", "inicial": 2 },
    { "id": "mente", "nombre": "Mente", "corto": "Mente", "inicial": 2 }, { "id": "presencia", "nombre": "Presencia", "corto": "Presencia", "inicial": 2 }
  ],
  "habilidades": [
    { "id": "pelear", "nombre": "Pelear", "atributo": "cuerpo" }, { "id": "moverse", "nombre": "Moverse", "atributo": "agilidad" },
    { "id": "saber", "nombre": "Saber", "atributo": "mente" }, { "id": "notar", "nombre": "Notar", "atributo": "mente" }, { "id": "convencer", "nombre": "Convencer", "atributo": "presencia" }
  ],
  "dados": { "prueba": "1d20", "critico": 20 },
  "descansos": [ { "id": "descanso", "nombre": "Descanso", "devuelve": [ { "que": "hp", "cuanto": "todo" } ] } ],
  "combate": { "iniciativa": "1d20 + agilidad", "estados": [
    { "id": "aturdido", "nombre": "Aturdido", "texto": "Pierde su siguiente turno." }, { "id": "herido", "nombre": "Herido", "texto": "Tira con desventaja hasta que lo atiendan." }, { "id": "derribado", "nombre": "Derribado", "texto": "Gasta su movimiento en levantarse." }
  ] },
  "hoja_pj": [ { "titulo": "Personaje", "campos": [ { "id": "motivacion", "tipo": "texto", "nombre": "Motivación" }, { "id": "apariencia", "tipo": "texto_largo", "nombre": "Apariencia" } ] } ]
}
"""

/**
 * Sistema percentil propio: se tira 1d100 y se gana con el valor o menos. La mecánica es la común de los juegos d100; los
 * nombres, valores y textos son nuestros.
 */
internal const val PERCENTIL_JSON = """
{
  "id": "percentil", "nombre": "Percentil (d100)", "fuente": "Ygdrasil", "licencia": "GPL-3.0", "autor": "Ygdrasil",
  "vocabulario": { "hp": { "nombre": "Aguante", "corto": "Aguante" }, "ac": { "nombre": "Protección", "corto": "Prot." }, "abilities": { "nombre": "Atributos" }, "skills": { "nombre": "Habilidades" }, "initiative": { "nombre": "Iniciativa" }, "speed": { "nombre": "Movimiento" }, "level": { "nombre": "Nivel" }, "saves": { "nombre": "Resistencias" }, "conditions": { "nombre": "Estados" }, "traits": { "nombre": "Rasgos" }, "cr": { "nombre": "Amenaza", "corto": "Amenaza" }, "xp": { "nombre": "Experiencia", "corto": "EXP" }, "hp_temp": { "nombre": "Aguante temporal", "corto": "Temp." } },
  "atributos": [
    { "id": "vigor", "nombre": "Vigor", "corto": "VIG", "inicial": 10 }, { "id": "talla", "nombre": "Talla", "corto": "TAL", "inicial": 10 }, { "id": "reflejos", "nombre": "Reflejos", "corto": "REF", "inicial": 10 },
    { "id": "ingenio", "nombre": "Ingenio", "corto": "ING", "inicial": 10 }, { "id": "voluntad", "nombre": "Voluntad", "corto": "VOL", "inicial": 10 }, { "id": "trato", "nombre": "Trato", "corto": "TRA", "inicial": 10 }
  ],
  "derivados": [
    { "id": "aguante_base", "nombre": "Aguante inicial", "formula": "ceil((vigor + talla) / 2)" },
    { "id": "temple", "nombre": "Temple", "formula": "voluntad * 5" },
    { "id": "herida_grave", "nombre": "Herida grave desde", "formula": "ceil((vigor + talla) / 4)" }
  ],
  "habilidades": [
    { "id": "esquivar", "nombre": "Esquivar", "total": "reflejos * 2" }, { "id": "pelea", "nombre": "Pelea", "total": "25 + reflejos" }, { "id": "punteria", "nombre": "Puntería", "total": "15 + reflejos" },
    { "id": "escabullirse", "nombre": "Escabullirse", "total": "10 + reflejos" }, { "id": "escalar", "nombre": "Escalar y saltar", "total": "20 + vigor" }, { "id": "observar", "nombre": "Observar", "total": "15 + ingenio" },
    { "id": "escuchar", "nombre": "Escuchar", "total": "15 + ingenio" }, { "id": "investigar", "nombre": "Investigar", "total": "5 + ingenio * 2" }, { "id": "saber", "nombre": "Saber general", "total": "ingenio * 3" }, { "id": "curar", "nombre": "Curar", "total": "10 + ingenio" },
    { "id": "persuadir", "nombre": "Persuadir", "total": "5 + trato * 2" }, { "id": "intimidar", "nombre": "Intimidar", "total": "5 + trato + vigor" }, { "id": "mentir", "nombre": "Mentir", "total": "5 + trato * 2" }, { "id": "oficio", "nombre": "Oficio", "total": "5 + ingenio" }
  ],
  "salvaciones": [
    { "id": "res_cuerpo", "nombre": "Resistir con el cuerpo", "total": "vigor * 5" }, { "id": "res_reflejos", "nombre": "Reaccionar", "total": "reflejos * 5" }, { "id": "res_mente", "nombre": "Resistir con la mente", "total": "voluntad * 5" }
  ],
  "recursos": [ { "id": "fortuna", "nombre": "Fortuna", "maximo": "ceil(voluntad / 4)", "recarga": ["noche"] } ],
  "dados": { "prueba": "1d100", "lectura": "bajo" },
  "descansos": [ { "id": "noche", "nombre": "Noche de descanso", "devuelve": [ { "que": "hp", "cuanto": "max(1, floor(vigor / 5))" } ] } ],
  "combate": { "iniciativa": "reflejos + 1d10", "estados": [
    { "id": "sangrando", "nombre": "Sangrando", "texto": "Pierde 1 de Aguante al final de su turno hasta que lo curen." }, { "id": "herida_grave_estado", "nombre": "Herida grave", "texto": "Sus tiradas se hacen con la mitad del valor." },
    { "id": "derribado", "nombre": "Derribado", "texto": "Gasta su movimiento en levantarse. Pegarle de cerca es más fácil." }, { "id": "espantado", "nombre": "Espantado", "texto": "No se acerca a lo que lo espanta." }, { "id": "inconsciente", "nombre": "Inconsciente", "texto": "No actúa ni se defiende." }
  ] },
  "referencia": [
    { "titulo": "Cómo se lee la tirada", "renglones": [
      { "nombre": "Éxito", "texto": "Sacar el valor de la habilidad o menos." }, { "nombre": "Éxito difícil", "texto": "Sacar la mitad del valor o menos." },
      { "nombre": "Éxito extremo", "texto": "Sacar la quinta parte del valor o menos." }, { "nombre": "Desastre", "texto": "Sacar 100, o más de 95 si el valor es menor de 50." }
    ] },
    { "titulo": "Dificultad", "renglones": [
      { "nombre": "Normal", "texto": "Basta un éxito." }, { "nombre": "Difícil", "texto": "Pide un éxito difícil." }, { "nombre": "Casi imposible", "texto": "Pide un éxito extremo." },
      { "nombre": "Contra alguien", "texto": "Los dos tiran: gana el mejor grado de éxito; si empatan, quien tenga el valor más alto." }
    ] },
    { "titulo": "Mejorar", "renglones": [ { "nombre": "Después de la aventura", "texto": "Por cada habilidad usada con éxito, tira 1d100: si sacas más que su valor, súbela 1d6." } ] }
  ],
  "hoja_pj": [ { "titulo": "Personaje", "campos": [ { "id": "ocupacion", "tipo": "texto", "nombre": "Ocupación" }, { "id": "vinculo", "tipo": "texto", "nombre": "A quién protege" }, { "id": "secreto", "tipo": "texto_largo", "nombre": "Lo que calla" } ] } ]
}
"""

/** Minúsculas, sin acentos y con guiones bajos: «Trato con animales» → `trato_con_animales`. */
fun systemId(name: String): String = name.trim().lowercase().map { ch -> ACCENTED.indexOf(ch).let { if (it < 0) ch else PLAIN[it] } }.joinToString("")
    .replace(Regex("[^a-z0-9]+"), "_").trim('_').let { if (it.firstOrNull()?.isDigit() == true) "n$it" else it }

private const val ACCENTED = "áéíóúüñ"
private const val PLAIN = "aeiouun"

/** Guarda valores de ficha para sistemas que no son 5e. */
val SystemTemplate.isGeneric: Boolean get() = atributos.none { it.guardar.startsWith("stats.abilities.") }

/**
 * Un sistema como texto que cualquiera puede escribir, un dato por renglón: `Agilidad = 2`, `Sigilo = Agilidad`,
 * `Defensa = 10 + Agilidad`. Las fórmulas pueden usar los nombres tal como se escribieron.
 */
data class SystemDraft(
    val name: String = "", val attributes: String = "", val modifier: String = "", val skills: String = "", val derived: String = "",
    val resources: String = "", val rests: String = "", val states: String = "", val fields: String = "",
    val check: String = "1d20", val under: Boolean = false, val initiative: String = "", val hp: String = "Vida", val armor: String = "Defensa",
) {
    private fun lines(text: String): List<Pair<String, String>> = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        .map { l -> l.substringBefore('=').trim() to l.substringAfter('=', "").trim() }

    /** La plantilla lista para usar. Lanza [TemplateError] con el renglón que falla. [base] conserva lo que aquí no se edita. */
    fun build(id: String, base: SystemTemplate): SystemTemplate {
        if (name.isBlank()) throw TemplateError("Ponle nombre al sistema")
        val attrs = lines(attributes)
        if (attrs.isEmpty()) throw TemplateError("Escribe al menos un atributo")
        val known = (attrs + lines(skills) + lines(derived)).map { it.first }.filter { systemId(it).isNotEmpty() }.distinct().sortedByDescending { it.length }
        // «Trato con animales» dentro de una fórmula pasa a su id; los nombres largos van primero para que no se partan.
        fun formula(src: String): String {
            val folded = src.lowercase().map { ch -> ACCENTED.indexOf(ch).let { if (it < 0) ch else PLAIN[it] } }.joinToString("")
            return known.fold(folded) { s, n -> s.replace(Regex("(?<![a-z0-9_])" + Regex.escape(systemId(n).replace('_', ' ')) + "(?![a-z0-9_])"), systemId(n)) }
        }
        val attrIds = attrs.map { systemId(it.first) }.toSet()
        val restIds = lines(rests).map { systemId(it.first) }
        val old = base.atributos.associateBy { it.id }
        val t = base.copy(
            id = id, nombre = name.trim(), autor = "", fuente = "", licencia = "",
            vocabulario = base.vocabulario + mapOf("hp" to Termino(hp.ifBlank { "Vida" }.trim()), "ac" to Termino(armor.ifBlank { "Defensa" }.trim())),
            atributos = attrs.map { (n, v) ->
                val start = if (v.isBlank()) 0.0 else v.replace(',', '.').toDoubleOrNull() ?: throw TemplateError("«$n = $v»: el valor inicial de un atributo es un número")
                Atributo(systemId(n), n, old[systemId(n)]?.corto ?: n, start, modifier.trim())
            },
            entrenamiento = base.entrenamiento, salvaciones = emptyList(),
            habilidades = lines(skills).map { (n, v) ->
                val a = systemId(v)
                if (v.isBlank()) Habilidad(systemId(n), n, total = "0") else if (a in attrIds) Habilidad(systemId(n), n, a) else Habilidad(systemId(n), n, total = formula(v))
            },
            derivados = lines(derived).map { (n, v) -> if (v.isBlank()) throw TemplateError("«$n» necesita su fórmula: $n = 10 + …") else Derivado(systemId(n), n, formula(v)) },
            recursos = lines(resources).map { (n, v) ->
                val rest = v.substringAfter('|', "").trim()
                if (rest.isNotEmpty() && systemId(rest) !in restIds) throw TemplateError("«$n» se recarga con «$rest», que no está en los descansos")
                Recurso(systemId(n), n, formula(v.substringBefore('|').trim()).ifBlank { "1" }, listOfNotNull(systemId(rest).takeIf { rest.isNotEmpty() }))
            },
            descansos = lines(rests).map { (n, v) -> Descanso(systemId(n), n, if (v.isBlank()) emptyList() else listOf(Recuperacion("hp", if (systemId(v) in listOf("todo", "mitad")) systemId(v) else formula(v)))) },
            combate = base.combate.copy(iniciativa = formula(initiative.ifBlank { "1d20" }), estados = lines(states).map { (n, v) -> Estado(systemId(n), n, texto = v) }),
            dados = ReglaDados(check.trim().lowercase().ifBlank { "1d20" }, ventaja = base.dados.ventaja, critico = base.dados.critico.takeIf { check.trim() == base.dados.prueba }, lectura = if (under) "bajo" else "superar"),
            hojaPj = listOf(Seccion("Personaje", lines(fields).map { (n, v) -> Campo("campo_" + systemId(n), if (v.lowercase().startsWith("largo")) TipoCampo.TEXTO_LARGO else TipoCampo.TEXTO, n) })).filter { it.campos.isNotEmpty() },
            bloqueCriatura = emptyList(), clases = emptyList(), razas = emptyList(),
        )
        return SystemRegistry.checked(t)
    }

    companion object {
        fun of(t: SystemTemplate): SystemDraft {
            val names = (t.atributos.map { it.id to it.nombre } + t.habilidades.map { it.id to it.nombre } + t.derivados.map { it.id to it.nombre }).toMap()
            /** Los ids de una fórmula vuelven a ser nombres; si dos nombres chocan se dejan los ids. */
            fun readable(f: String) = Regex("[a-z_][a-z0-9_]*").replace(f) { m -> names[m.value]?.takeIf { n -> systemId(n) == m.value } ?: m.value }
            fun rows(list: List<Pair<String, String>>) = list.joinToString("\n") { (n, v) -> if (v.isBlank()) n else "$n = $v" }
            fun number(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()
            return SystemDraft(
                name = t.nombre, attributes = rows(t.atributos.map { it.nombre to number(it.inicial) }), modifier = t.atributos.firstOrNull()?.modificador.orEmpty(),
                skills = rows((t.habilidades + t.salvaciones).map { h -> h.nombre to (h.total.takeIf { it.isNotBlank() && it != "0" }?.let(::readable) ?: names[h.atributo].orEmpty()) }),
                derived = rows(t.derivados.map { it.nombre to readable(it.formula) }),
                resources = rows(t.recursos.filter { it.maximo.isNotBlank() }.map { r -> r.nombre to readable(r.maximo) + (r.recarga.firstOrNull()?.let { id -> t.descansos.firstOrNull { it.id == id } }?.let { " | ${it.nombre}" } ?: "") }),
                rests = rows(t.descansos.map { d -> d.nombre to (d.devuelve.firstOrNull { it.que == "hp" }?.cuanto?.let(::readable) ?: "") }),
                states = rows(t.combate.estados.map { it.nombre to it.texto }),
                fields = rows(t.hojaPj.flatMap { it.campos }.filter { it.tipo == TipoCampo.TEXTO || it.tipo == TipoCampo.TEXTO_LARGO }.map { it.nombre to if (it.tipo == TipoCampo.TEXTO_LARGO) "largo" else "" }),
                check = t.dados.prueba, under = t.dados.lectura == "bajo", initiative = readable(t.combate.iniciativa),
                hp = t.term("hp").nombre, armor = t.term("ac").nombre,
            )
        }
    }
}
