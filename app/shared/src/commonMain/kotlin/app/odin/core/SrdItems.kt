package app.odin.core

/**
 * Objetos base del SRD 5.1 (Wizards of the Coast, CC-BY-4.0; ver THIRD_PARTY.md), traducidos por nosotros.
 * Sirven para crear objetos copiando sus datos ("Arco largo" → "Arco básico"). Precios en po/pp/pc y pesos en lb.
 */
object SrdItems {
    private const val SM = "Armas sencillas cuerpo a cuerpo"
    private const val SR = "Armas sencillas a distancia"
    private const val MM = "Armas marciales cuerpo a cuerpo"
    private const val MR = "Armas marciales a distancia"

    private fun w(name: String, cat: String, price: String, damage: String, type: String, weight: String, range: String, vararg tags: String, versatile: String = "") =
        name to ItemProfile(
            type = ItemType.WEAPON, category = cat, slot = if ("Dos manos" in tags) "Dos manos" else "Una mano",
            range = range, damage = damage, damageType = type, versatile = versatile, price = price, weight = weight, tags = tags.toList(),
        )

    private fun a(name: String, cat: String, price: String, ac: String, weight: String, vararg tags: String) =
        name to ItemProfile(type = ItemType.ARMOR, category = cat, slot = if (cat == "Escudo") "Escudo" else "Armadura", armorClass = ac, price = price, weight = weight, tags = tags.toList())

    private fun g(name: String, price: String, weight: String, description: String = "", type: ItemType = ItemType.GEAR) =
        name to ItemProfile(type = type, category = "Equipo de aventurero", price = price, weight = weight, description = description)

    val weapons: List<Pair<String, ItemProfile>> = listOf(
        w("Clava", SM, "1 pp", "1d4", "contundente", "2 lb", "5 pies", "Ligera"),
        w("Daga", SM, "2 po", "1d4", "perforante", "1 lb", "20/60", "Sutil", "Ligera", "Arrojadiza"),
        w("Gran clava", SM, "2 pp", "1d8", "contundente", "10 lb", "5 pies", "Dos manos"),
        w("Hacha de mano", SM, "5 po", "1d6", "cortante", "2 lb", "20/60", "Ligera", "Arrojadiza"),
        w("Jabalina", SM, "5 pp", "1d6", "perforante", "2 lb", "30/120", "Arrojadiza"),
        w("Martillo ligero", SM, "2 po", "1d4", "contundente", "2 lb", "20/60", "Ligera", "Arrojadiza"),
        w("Maza", SM, "5 po", "1d6", "contundente", "4 lb", "5 pies"),
        w("Bastón", SM, "2 pp", "1d6", "contundente", "4 lb", "5 pies", "Versátil", versatile = "1d8"),
        w("Hoz", SM, "1 po", "1d4", "cortante", "2 lb", "5 pies", "Ligera"),
        w("Lanza", SM, "1 po", "1d6", "perforante", "3 lb", "20/60", "Arrojadiza", "Versátil", versatile = "1d8"),
        w("Ballesta ligera", SR, "25 po", "1d8", "perforante", "5 lb", "80/320", "Munición", "Recarga", "Dos manos"),
        w("Dardo", SR, "5 pc", "1d4", "perforante", "1/4 lb", "20/60", "Sutil", "Arrojadiza"),
        w("Arco corto", SR, "25 po", "1d6", "perforante", "2 lb", "80/320", "Munición", "Dos manos"),
        w("Honda", SR, "1 pp", "1d4", "contundente", "0 lb", "30/120", "Munición"),
        w("Hacha de batalla", MM, "10 po", "1d8", "cortante", "4 lb", "5 pies", "Versátil", versatile = "1d10"),
        w("Mangual", MM, "10 po", "1d8", "contundente", "2 lb", "5 pies"),
        w("Guja", MM, "20 po", "1d10", "cortante", "6 lb", "10 pies", "Pesada", "Alcance", "Dos manos"),
        w("Gran hacha", MM, "30 po", "1d12", "cortante", "7 lb", "5 pies", "Pesada", "Dos manos"),
        w("Espadón", MM, "50 po", "2d6", "cortante", "6 lb", "5 pies", "Pesada", "Dos manos"),
        w("Alabarda", MM, "20 po", "1d10", "cortante", "6 lb", "10 pies", "Pesada", "Alcance", "Dos manos"),
        w("Lanza de caballería", MM, "10 po", "1d12", "perforante", "6 lb", "10 pies", "Alcance", "Especial"),
        w("Espada larga", MM, "15 po", "1d8", "cortante", "3 lb", "5 pies", "Versátil", versatile = "1d10"),
        w("Mazo", MM, "10 po", "2d6", "contundente", "10 lb", "5 pies", "Pesada", "Dos manos"),
        w("Lucero del alba", MM, "15 po", "1d8", "perforante", "4 lb", "5 pies"),
        w("Pica", MM, "5 po", "1d10", "perforante", "18 lb", "10 pies", "Pesada", "Alcance", "Dos manos"),
        w("Estoque", MM, "25 po", "1d8", "perforante", "2 lb", "5 pies", "Sutil"),
        w("Cimitarra", MM, "25 po", "1d6", "cortante", "3 lb", "5 pies", "Sutil", "Ligera"),
        w("Espada corta", MM, "10 po", "1d6", "perforante", "2 lb", "5 pies", "Sutil", "Ligera"),
        w("Tridente", MM, "5 po", "1d6", "perforante", "4 lb", "20/60", "Arrojadiza", "Versátil", versatile = "1d8"),
        w("Pico de guerra", MM, "5 po", "1d8", "perforante", "2 lb", "5 pies"),
        w("Martillo de guerra", MM, "15 po", "1d8", "contundente", "2 lb", "5 pies", "Versátil", versatile = "1d10"),
        w("Látigo", MM, "2 po", "1d4", "cortante", "3 lb", "10 pies", "Sutil", "Alcance"),
        w("Cerbatana", MR, "10 po", "1", "perforante", "1 lb", "25/100", "Munición", "Recarga"),
        w("Ballesta de mano", MR, "75 po", "1d6", "perforante", "3 lb", "30/120", "Munición", "Ligera", "Recarga"),
        w("Ballesta pesada", MR, "50 po", "1d10", "perforante", "18 lb", "100/400", "Munición", "Pesada", "Recarga", "Dos manos"),
        w("Arco largo", MR, "50 po", "1d8", "perforante", "2 lb", "150/600", "Munición", "Pesada", "Dos manos"),
        w("Red", MR, "1 po", "", "", "3 lb", "5/15", "Arrojadiza", "Especial"),
    )

    val armor: List<Pair<String, ItemProfile>> = listOf(
        a("Armadura acolchada", "Armadura ligera", "5 po", "11 + Des", "8 lb", "Desventaja en Sigilo"),
        a("Armadura de cuero", "Armadura ligera", "10 po", "11 + Des", "10 lb"),
        a("Armadura de cuero tachonado", "Armadura ligera", "45 po", "12 + Des", "13 lb"),
        a("Armadura de pieles", "Armadura intermedia", "10 po", "12 + Des (máx. 2)", "12 lb"),
        a("Camisote de mallas", "Armadura intermedia", "50 po", "13 + Des (máx. 2)", "20 lb"),
        a("Cota de escamas", "Armadura intermedia", "50 po", "14 + Des (máx. 2)", "45 lb", "Desventaja en Sigilo"),
        a("Coraza", "Armadura intermedia", "400 po", "14 + Des (máx. 2)", "20 lb"),
        a("Media armadura", "Armadura intermedia", "750 po", "15 + Des (máx. 2)", "40 lb", "Desventaja en Sigilo"),
        a("Cota de anillas", "Armadura pesada", "30 po", "14", "40 lb", "Desventaja en Sigilo"),
        a("Cota de mallas", "Armadura pesada", "75 po", "16", "55 lb", "Fuerza 13", "Desventaja en Sigilo"),
        a("Armadura de bandas", "Armadura pesada", "200 po", "17", "60 lb", "Fuerza 15", "Desventaja en Sigilo"),
        a("Armadura de placas", "Armadura pesada", "1500 po", "18", "65 lb", "Fuerza 15", "Desventaja en Sigilo"),
        a("Escudo", "Escudo", "10 po", "+2", "6 lb"),
    )

    val gear: List<Pair<String, ItemProfile>> = listOf(
        g("Mochila", "2 po", "5 lb"),
        g("Saco de dormir", "1 po", "7 lb"),
        g("Manta", "5 pp", "3 lb"),
        g("Cuerda de cáñamo (50 pies)", "1 po", "10 lb"),
        g("Cuerda de seda (50 pies)", "10 po", "5 lb"),
        g("Raciones (1 día)", "5 pp", "2 lb"),
        g("Odre", "2 pp", "5 lb", "Lleno pesa 5 lb."),
        g("Antorcha", "1 pc", "1 lb", "Arde 1 hora: luz brillante en 20 pies y tenue 20 pies más."),
        g("Yesquero", "5 pp", "1 lb"),
        g("Linterna sorda", "5 po", "2 lb"),
        g("Frasco de aceite", "1 pp", "1 lb"),
        g("Vela", "1 pc", "0 lb"),
        g("Poción de curación", "50 po", "1/2 lb", "Recuperas 2d4 + 2 puntos de golpe al beberla.", ItemType.POTION),
        g("Antitoxina", "50 po", "0 lb", "Ventaja en salvaciones contra veneno durante 1 hora.", ItemType.POTION),
        g("Agua bendita", "25 po", "1 lb", "Se arroja: 2d6 de daño radiante a infernales y muertos vivientes."),
        g("Fuego de alquimista", "50 po", "1 lb", "Se arroja: 1d4 de daño de fuego al inicio de cada turno hasta apagarlo."),
        g("Vial de ácido", "25 po", "1 lb", "Se arroja: 2d6 de daño de ácido."),
        g("Botiquín de sanador", "5 po", "3 lb", "10 usos: estabiliza a una criatura con 0 PG sin tirada de Medicina.", ItemType.TOOL),
        g("Herramientas de ladrón", "25 po", "1 lb", type = ItemType.TOOL),
        g("Equipo de escalada", "25 po", "12 lb", type = ItemType.TOOL),
        g("Palanca", "2 po", "5 lb", "Ventaja en pruebas de Fuerza donde sirva hacer palanca.", ItemType.TOOL),
        g("Martillo", "1 po", "3 lb", type = ItemType.TOOL),
        g("Pala", "2 po", "5 lb", type = ItemType.TOOL),
        g("Pitón", "5 pc", "1/4 lb"),
        g("Garfio", "2 po", "4 lb"),
        g("Grilletes", "2 po", "6 lb"),
        g("Abrojos (bolsa de 20)", "1 po", "2 lb"),
        g("Bolas de rodamiento (1000)", "1 po", "2 lb"),
        g("Espejo de acero", "5 po", "1/2 lb"),
        g("Flechas (20)", "1 po", "1 lb"),
        g("Virotes de ballesta (20)", "1 po", "1 1/2 lb"),
        g("Balas de honda (20)", "4 pc", "1 1/2 lb"),
        g("Agujas de cerbatana (50)", "1 po", "1 lb"),
        g("Carcaj", "1 po", "1 lb"),
        g("Bolsa de componentes", "25 po", "2 lb"),
        g("Foco arcano (cristal)", "10 po", "1 lb"),
        g("Foco druídico (ramita de muérdago)", "1 po", "0 lb"),
        g("Símbolo sagrado (amuleto)", "5 po", "1 lb"),
        g("Libro de conjuros", "50 po", "3 lb"),
        g("Utensilios de cocina", "2 pp", "1 lb"),
        g("Tienda para dos", "2 po", "20 lb"),
        g("Tiza", "1 pc", "0 lb"),
        g("Tinta (frasco)", "10 po", "0 lb"),
        g("Pluma para escribir", "2 pc", "0 lb"),
        g("Pergamino (hoja)", "1 pp", "0 lb"),
        g("Estuche para mapas", "1 po", "1 lb"),
        g("Bolsa", "5 pp", "1 lb"),
        g("Saco", "1 pc", "1/2 lb"),
        g("Cofre", "5 po", "25 lb"),
        g("Paquete de explorador", "10 po", "59 lb", "Mochila, saco de dormir, utensilios de cocina, yesquero, 10 antorchas, 10 días de raciones, odre y 50 pies de cuerda de cáñamo."),
        g("Paquete de mazmorrero", "12 po", "61 1/2 lb", "Mochila, palanca, martillo, 10 pitones, 10 antorchas, yesquero, 10 días de raciones, odre y 50 pies de cuerda de cáñamo."),
        g("Paquete de sacerdote", "19 po", "24 lb", "Mochila, manta, 10 velas, yesquero, caja de limosnas, 2 bloques de incienso, incensario, vestimentas, 2 días de raciones y odre."),
        g("Paquete de ladrón", "16 po", "44 1/2 lb", "Mochila, 1000 bolas de rodamiento, 10 pies de cordel, campana, 5 velas, palanca, martillo, 10 pitones, linterna sorda, 2 frascos de aceite, 5 días de raciones, yesquero y odre."),
    )

    val all: List<Pair<String, ItemProfile>> = weapons + armor + gear
}
