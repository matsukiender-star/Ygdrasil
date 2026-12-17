package app.odin.core

/** Artículo plantilla de un oficio con rango de precio (p. ej. pan: 1 a 4 po). */
data class ShopItemTemplate(
    val name: String,
    val minPrice: Int,
    val maxPrice: Int,
    val unit: String = "po",
    val minQty: Int = 1,
    val maxQty: Int = 5,
    val type: ItemType = ItemType.GEAR,
    val magic: Boolean = false,
    val note: String = "",
)

/** Renglón ya tirado para el inventario de una tienda dinámica. */
data class ShopStockRow(
    val name: String,
    val quantity: Int,
    val price: Int,
    val unit: String,
    val type: ItemType,
    val secret: Boolean = false,
    val magic: Boolean = false,
    val note: String = "",
) {
    val priceText: String get() = "$price $unit"
}

/**
 * Tiendas dinámicas por oficio: vendedor acorde al oficio, inventario de artículos con precio al azar
 * dentro de un rango y un objeto secreto (a veces mágico) relacionado con el oficio.
 */
object ShopGenerator {
    val shopTypes: List<String> = listOf(
        "Panadería", "Herrería", "Boticario", "Taberna", "Posada", "Tienda general", "Casa de empeño", "Librería arcana",
    )

    fun vendorTitle(shopType: String): String = when (shopType) {
        "Panadería" -> "Panadero"
        "Herrería" -> "Herrero"
        "Boticario" -> "Boticario"
        "Taberna" -> "Tabernero"
        "Posada" -> "Posadero"
        "Casa de empeño" -> "Prestamista"
        "Librería arcana" -> "Librero arcano"
        else -> "Tendero"
    }

    /** Genera de 4 a 6 artículos del oficio (con precio dentro de su rango) más 1 objeto secreto del oficio. */
    fun generateStock(shopType: String, seed: Int): List<ShopStockRow> {
        val r = SeededRandom(seed)
        val pool = catalog[shopType] ?: generalCatalog
        val picked = pool.shuffledWith(r).take(minOf(pool.size, r.int(4, 6)))
        val regular = picked.map { tpl ->
            ShopStockRow(
                name = tpl.name,
                quantity = r.int(tpl.minQty, tpl.maxQty),
                price = r.int(tpl.minPrice, tpl.maxPrice),
                unit = tpl.unit,
                type = tpl.type,
                secret = false,
                magic = tpl.magic,
                note = tpl.note,
            )
        }
        val secretPool = secretCatalog[shopType] ?: generalSecrets
        val sec = r.pick(secretPool)
        val secretRow = ShopStockRow(
            name = sec.name,
            quantity = 1,
            price = r.int(sec.minPrice, sec.maxPrice),
            unit = sec.unit,
            type = sec.type,
            secret = true,
            magic = sec.magic,
            note = sec.note,
        )
        return regular + secretRow
    }

    fun formatStockSummary(rows: List<ShopStockRow>): String = rows.filterNot { it.secret }.joinToString("\n") { row ->
        "• ${row.name} ×${row.quantity} — ${row.priceText}"
    }

    fun formatSecretSummary(rows: List<ShopStockRow>): String {
        val sec = rows.firstOrNull { it.secret } ?: return ""
        val tag = if (sec.magic) " (Mágico)" else " (Especial)"
        return "${sec.name}$tag — ${sec.priceText}. ${sec.note}".trim()
    }

    fun toInventoryItems(rows: List<ShopStockRow>): List<InventoryItem> = rows.map { row ->
        val noteParts = buildList {
            add("Precio: ${row.priceText}")
            if (row.secret) add("Secreto (solo a conocidos)")
            if (row.magic) add("Mágico")
            if (row.note.isNotBlank()) add(row.note)
        }
        InventoryItem(
            id = newId("inv"),
            name = row.name,
            quantity = row.quantity,
            note = noteParts.joinToString(" · "),
            profile = ItemProfile(
                type = row.type,
                rarity = if (row.magic) Rarity.UNCOMMON else Rarity.COMMON,
                price = row.priceText,
                description = row.note,
                tags = buildList {
                    if (row.secret) add("secreto")
                    if (row.magic) add("mágico")
                },
            ),
        )
    }

    private fun <T> List<T>.shuffledWith(r: SeededRandom): List<T> {
        val copy = toMutableList()
        for (i in copy.lastIndex downTo 1) {
            val j = r.int(0, i)
            val tmp = copy[i]
            copy[i] = copy[j]
            copy[j] = tmp
        }
        return copy
    }

    private val catalog: Map<String, List<ShopItemTemplate>> = mapOf(
        "Panadería" to listOf(
            ShopItemTemplate("Pan artesanal", 1, 4, "po", 3, 10, ItemType.GEAR, note = "Recién horneado"),
            ShopItemTemplate("Pan especiado de miel", 2, 5, "po", 2, 6, ItemType.GEAR, note = "Dulce y duradero"),
            ShopItemTemplate("Empanada de carne", 1, 3, "po", 3, 8, ItemType.GEAR),
            ShopItemTemplate("Raciones de viaje (5 días)", 2, 5, "po", 2, 6, ItemType.GEAR),
            ShopItemTemplate("Tarta de frutos rojos", 3, 7, "po", 1, 3, ItemType.GEAR),
            ShopItemTemplate("Bollo de canela", 1, 2, "po", 4, 12, ItemType.GEAR),
        ),
        "Herrería" to listOf(
            ShopItemTemplate("Daga templada", 2, 5, "po", 2, 6, ItemType.WEAPON),
            ShopItemTemplate("Espada corta", 10, 18, "po", 1, 4, ItemType.WEAPON),
            ShopItemTemplate("Espada larga", 15, 28, "po", 1, 3, ItemType.WEAPON),
            ShopItemTemplate("Hacha de mano", 5, 10, "po", 2, 5, ItemType.WEAPON),
            ShopItemTemplate("Escudo reforzado de roble", 9, 16, "po", 1, 4, ItemType.ARMOR),
            ShopItemTemplate("Cota de malla", 65, 95, "po", 1, 2, ItemType.ARMOR),
            ShopItemTemplate("Juego de herraduras y clavos", 1, 4, "po", 2, 8, ItemType.TOOL),
        ),
        "Boticario" to listOf(
            ShopItemTemplate("Poción de curación", 40, 65, "po", 1, 4, ItemType.POTION, magic = true, note = "Recupera 2d4+2 PG"),
            ShopItemTemplate("Antídoto", 35, 60, "po", 1, 3, ItemType.POTION),
            ShopItemTemplate("Ungüento cicatrizante", 5, 15, "po", 2, 5, ItemType.GEAR),
            ShopItemTemplate("Frasco de ácido", 20, 35, "po", 1, 3, ItemType.GEAR),
            ShopItemTemplate("Hierbas calmantes", 3, 9, "po", 2, 6, ItemType.GEAR),
            ShopItemTemplate("Incienso purificador", 6, 14, "po", 2, 5, ItemType.GEAR),
        ),
        "Taberna" to listOf(
            ShopItemTemplate("Estofado de jabalí", 1, 3, "po", 4, 12, ItemType.GEAR),
            ShopItemTemplate("Jarra de cerveza negra", 1, 2, "po", 5, 15, ItemType.GEAR),
            ShopItemTemplate("Botella de vino de la sierra", 4, 12, "po", 2, 6, ItemType.GEAR),
            ShopItemTemplate("Licor enano añejo", 10, 25, "po", 1, 3, ItemType.GEAR),
            ShopItemTemplate("Tabla de quesos y pan", 2, 5, "po", 3, 8, ItemType.GEAR),
        ),
        "Posada" to listOf(
            ShopItemTemplate("Cuarto privado (noche)", 2, 6, "po", 2, 6, ItemType.GEAR),
            ShopItemTemplate("Establo y forraje", 1, 3, "po", 2, 6, ItemType.GEAR),
            ShopItemTemplate("Cena caliente y caldo", 1, 4, "po", 4, 10, ItemType.GEAR),
            ShopItemTemplate("Raciones empacadas", 2, 5, "po", 2, 6, ItemType.GEAR),
            ShopItemTemplate("Manta gruesa de lana", 2, 5, "po", 1, 4, ItemType.GEAR),
        ),
        "Casa de empeño" to listOf(
            ShopItemTemplate("Brújula de latón", 8, 20, "po", 1, 2, ItemType.TOOL),
            ShopItemTemplate("Reloj de bolsillo averiado", 12, 30, "po", 1, 2, ItemType.TREASURE),
            ShopItemTemplate("Juego de ganzúas usadas", 20, 35, "po", 1, 2, ItemType.TOOL),
            ShopItemTemplate("Anillo de plata grabado", 15, 40, "po", 1, 3, ItemType.RING),
            ShopItemTemplate("Catalejo rayado", 45, 90, "po", 1, 1, ItemType.TOOL),
        ),
        "Librería arcana" to listOf(
            ShopItemTemplate("Tinta arcana (frasco)", 10, 20, "po", 2, 5, ItemType.GEAR),
            ShopItemTemplate("Pergamino en blanco (pack 5)", 5, 12, "po", 2, 6, ItemType.GEAR),
            ShopItemTemplate("Foco arcano de cristal", 12, 25, "po", 1, 3, ItemType.WONDROUS),
            ShopItemTemplate("Pergamino de Detectar magia", 40, 75, "po", 1, 2, ItemType.SCROLL, magic = true),
            ShopItemTemplate("Tratado de historia local", 8, 22, "po", 1, 2, ItemType.GEAR),
        ),
    )

    private val generalCatalog: List<ShopItemTemplate> = listOf(
        ShopItemTemplate("Cuerda de cáñamo (50 pies)", 1, 3, "po", 2, 6, ItemType.GEAR),
        ShopItemTemplate("Linterna sorda", 8, 15, "po", 1, 4, ItemType.GEAR),
        ShopItemTemplate("Antorchas (pack 5)", 1, 2, "po", 3, 10, ItemType.GEAR),
        ShopItemTemplate("Capa encerada impermeable", 4, 10, "po", 1, 4, ItemType.GEAR),
        ShopItemTemplate("Mochila de explorador", 5, 12, "po", 1, 4, ItemType.GEAR),
    )

    private val secretCatalog: Map<String, List<ShopItemTemplate>> = mapOf(
        "Panadería" to listOf(
            ShopItemTemplate("Pan trenzado de harina lunar", 45, 90, "po", 1, 1, ItemType.WONDROUS, magic = true, note = "Al comerlo quita 1 nivel de agotamiento."),
            ShopItemTemplate("Receta cifrada del gremio de panaderos", 30, 65, "po", 1, 1, ItemType.GEAR, magic = false, note = "En realidad contiene un mapa de túneles bajo el mercado."),
        ),
        "Herrería" to listOf(
            ShopItemTemplate("Daga de plata fría", 95, 160, "po", 1, 1, ItemType.WEAPON, magic = true, note = "Ignora resistencia de espectros y licántropos."),
            ShopItemTemplate("Llave maestra forjada a escondidas", 60, 120, "po", 1, 1, ItemType.TOOL, magic = false, note = "Abre las rejas del distrito viejo."),
        ),
        "Boticario" to listOf(
            ShopItemTemplate("Elixir de visión nocturna", 75, 140, "po", 1, 1, ItemType.POTION, magic = true, note = "Concede visión en la oscuridad 60 pies durante 1 hora."),
            ShopItemTemplate("Veneno de sueño profundo", 85, 150, "po", 1, 1, ItemType.POTION, magic = false, note = "Ilegal en la ciudad; CD 13 CON o duerme 1 hora."),
        ),
        "Taberna" to listOf(
            ShopItemTemplate("Botella de hidromiel feérico", 80, 150, "po", 1, 1, ItemType.POTION, magic = true, note = "Otorga ventaja en tiradas de Carisma por 1 hora."),
            ShopItemTemplate("Diario olvidado de un espía", 40, 90, "po", 1, 1, ItemType.GEAR, magic = false, note = "Dejado por un cliente que desapareció."),
        ),
        "Librería arcana" to listOf(
            ShopItemTemplate("Pergamino de Paso brumoso", 110, 190, "po", 1, 1, ItemType.SCROLL, magic = true, note = "Guardado en un volumen falso."),
            ShopItemTemplate("Grimorio incompleto con notas al margen", 90, 170, "po", 1, 1, ItemType.WONDROUS, magic = true, note = "Contiene 2 conjuros de nivel 1 y una advertencia."),
        ),
    )

    private val generalSecrets: List<ShopItemTemplate> = listOf(
        ShopItemTemplate("Anillo de sello de una casa caída", 65, 140, "po", 1, 1, ItemType.RING, magic = false, note = "Sirve para hacerse pasar por mensajero noble."),
        ShopItemTemplate("Amuleto de suerte gastado", 90, 175, "po", 1, 1, ItemType.WONDROUS, magic = true, note = "Permite repetir una tirada de salvación una sola vez."),
    )
}
