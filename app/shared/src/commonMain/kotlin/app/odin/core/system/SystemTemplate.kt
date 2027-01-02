package app.odin.core.system

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Un sistema de juego descrito como datos (ver docs/superpowers/specs/2026-12-17-plantilla-de-sistema-design.md).
 * Los nombres de los campos JSON van en español porque la comunidad escribirá estos archivos a mano.
 * Todo tiene valor por defecto: un sistema simple es un archivo corto.
 */
@Serializable
data class SystemTemplate(
    val id: String,
    val nombre: String,
    val version: String = "1",
    val fuente: String = "",
    val licencia: String = "",
    val autor: String = "",
    /** Nombre largo y corto de cada concepto que la app muestra: `hp`, `ac`, `cr`, `xp`, `spells`… */
    val vocabulario: Map<String, Termino> = emptyMap(),
    /** Funciones con nombre que usan las fórmulas, por ejemplo `mod(x) = floor((x-10)/2)`. */
    val funciones: List<Funcion> = emptyList(),
    val atributos: List<Atributo> = emptyList(),
    val entrenamiento: List<GradoEntrenamiento> = emptyList(),
    val habilidades: List<Habilidad> = emptyList(),
    val salvaciones: List<Habilidad> = emptyList(),
    /** Valores calculados (`bc`, `percepcion_pasiva`…). Pueden usar atributos, otros derivados y `nivel`. */
    val derivados: List<Derivado> = emptyList(),
    val dados: ReglaDados = ReglaDados(),
    /** Ids de lo que va en la franja de arriba de la hoja (CA, iniciativa, velocidad…). */
    val defensas: List<String> = emptyList(),
    val recursos: List<Recurso> = emptyList(),
    val descansos: List<Descanso> = emptyList(),
    val combate: ReglaCombate = ReglaCombate(),
    val referencia: List<TablaReferencia> = emptyList(),
    @SerialName("hoja_pj") val hojaPj: List<Seccion> = emptyList(),
    @SerialName("bloque_criatura") val bloqueCriatura: List<Seccion> = emptyList(),
    /** Con clases y razas, la app ayuda a crear personajes y a subirlos de nivel. */
    val clases: List<Clase> = emptyList(),
    val razas: List<Raza> = emptyList(),
)

/** Lo que una clase da en cada nivel. Las tablas ([trucos], [conocidos], [preparados]) tienen un número por nivel. */
@Serializable
data class Clase(
    val id: String,
    val nombre: String,
    /** Caras del dado de golpe. */
    val dado: Int = 8,
    val salvaciones: List<String> = emptyList(),
    val competencias: List<String> = emptyList(),
    /** Cuántas habilidades elige al empezar, de [habilidades] (vacío = de todas). */
    val elegir: Int = 0,
    val habilidades: List<String> = emptyList(),
    /** `completa`, `media` (desde el nivel 2), `media_arriba` (desde el 1, redondeando hacia arriba) o `pacto`. Vacío = sin conjuros. */
    val magia: String = "",
    /** Atributo con que lanza. */
    val aptitud: String = "",
    val trucos: List<Int> = emptyList(),
    val conocidos: List<Int> = emptyList(),
    val preparados: List<Int> = emptyList(),
    /** Niveles en que mejora características o toma una dote. */
    val mejoras: List<Int> = emptyList(),
    /** Niveles en que su subclase da algo; en el primero se elige. */
    val subclase: List<Int> = emptyList(),
    /** Nivel → rasgos. */
    val rasgos: Map<Int, List<String>> = emptyMap(),
    val recursos: List<RecursoClase> = emptyList(),
    val subclases: List<Subclase> = emptyList(),
)

@Serializable
data class Subclase(val nombre: String, val rasgos: Map<Int, List<String>> = emptyMap())

/** Un recurso con usos que da la clase: por [tabla] (uno por nivel de clase; 0 = todavía no) o por fórmula con `nivel_clase`. */
@Serializable
data class RecursoClase(
    val id: String, val nombre: String, val tabla: List<Int> = emptyList(), val maximo: String = "", val recarga: List<String> = emptyList(),
    /** Nivel desde el que también vuelve con un descanso corto (0 = nunca). */
    @SerialName("corto_desde") val cortoDesde: Int = 0,
)

@Serializable
data class Raza(
    val id: String,
    val nombre: String,
    val velocidad: Int = 30,
    val tamano: String = "",
    /** Cuánto suma a cada atributo. */
    val sumas: Map<String, Int> = emptyMap(),
    val idiomas: String = "",
    val rasgos: List<String> = emptyList(),
    val habilidades: List<String> = emptyList(),
    /** PG de más por nivel. */
    val pg: Int = 0,
    /** Lo que hay que elegir a mano. */
    val nota: String = "",
)

@Serializable
data class Termino(val nombre: String, val corto: String = nombre)

@Serializable
data class Funcion(val nombre: String, val parametros: List<String>, val formula: String)

@Serializable
data class Atributo(
    val id: String,
    val nombre: String,
    val corto: String = nombre,
    val inicial: Double = 10.0,
    /** Fórmula del modificador; `valor` es el puntaje. Vacía = el atributo no tiene modificador (d100, por ejemplo). */
    val modificador: String = "",
    /** A qué propiedad existente apunta (solo 5e de hoy): `stats.abilities.str`. Vacío = se guarda en `Entry.sheet`. */
    val guardar: String = "",
)

/** Un grado de competencia y cuánto suma (`bc`, `2*bc`, `nivel+2`…). */
@Serializable
data class GradoEntrenamiento(val id: String, val nombre: String, val suma: String = "0")

@Serializable
data class Habilidad(
    val id: String,
    val nombre: String,
    /** Id del atributo base; vacío si el sistema no usa atributos (por ejemplo porcentaje directo). */
    val atributo: String = "",
    /** Fórmula del total; por defecto `mod(<atributo>) + entrenamiento`. */
    val total: String = "",
    val guardar: String = "",
)

@Serializable
data class Derivado(val id: String, val nombre: String = id, val formula: String)

@Serializable
data class ReglaDados(
    /** Dado de una prueba: `1d20`, `1d100`, `2d6`… */
    val prueba: String = "1d20",
    val ventaja: Boolean = false,
    /** Resultado natural que es crítico (20 en 5e); null si no hay. */
    val critico: Int? = null,
    /** Cómo se lee: `superar` (total >= CD) o `bajo` (tirada <= objetivo, como d100). */
    val lectura: String = "superar",
)

@Serializable
data class Recurso(
    val id: String,
    val nombre: String,
    /** Fórmula del máximo (`nivel`, `mod(car)`…); vacía = lo escribe la persona. */
    val maximo: String = "",
    /** Ids de descansos que lo recargan. */
    val recarga: List<String> = emptyList(),
)

@Serializable
data class Descanso(
    val id: String,
    val nombre: String,
    /** Qué devuelve: id de recurso o `hp`, y cuánto (`todo`, `mitad` o una fórmula). */
    val devuelve: List<Recuperacion> = emptyList(),
)

@Serializable
data class Recuperacion(val que: String, val cuanto: String = "todo")

@Serializable
data class ReglaCombate(
    val iniciativa: String = "",
    /** Tipos de acción por turno (acción, adicional, reacción…). */
    val acciones: List<String> = emptyList(),
    /** Estados; con `niveles > 0` llevan número (agotamiento 1-6). */
    val estados: List<Estado> = emptyList(),
)

@Serializable
data class Estado(
    val id: String, val nombre: String, val niveles: Int = 0,
    /** Qué hace, en corto. Sale al marcarlo en combate y en la referencia de reglas. */
    val texto: String = "",
)

/** Una tabla de consulta rápida para dirigir (dificultades, cobertura…). */
@Serializable
data class TablaReferencia(val titulo: String, val renglones: List<RenglonReferencia>)

@Serializable
data class RenglonReferencia(val nombre: String, val texto: String)

/** Una sección de la hoja o del bloque de criatura, con sus campos en orden. */
@Serializable
data class Seccion(val titulo: String, val campos: List<Campo>)

@Serializable
data class Campo(
    /** Id de atributo, habilidad, derivado, recurso o un id propio para campos libres. */
    val id: String,
    val tipo: TipoCampo,
    val nombre: String = "",
    /** Para `tirada`: la fórmula que se tira al hacer clic. */
    val formula: String = "",
    val guardar: String = "",
)

@Serializable
enum class TipoCampo {
    @SerialName("numero") NUMERO,
    @SerialName("texto") TEXTO,
    @SerialName("texto_largo") TEXTO_LARGO,
    @SerialName("atributo") ATRIBUTO,
    @SerialName("habilidad") HABILIDAD,
    @SerialName("contador") CONTADOR,
    @SerialName("lista") LISTA,
    @SerialName("tirada") TIRADA,
    @SerialName("derivado") DERIVADO,
}
