package app.odin

import app.odin.core.*
import app.odin.core.api.Audience
import app.odin.core.api.CampaignApi
import app.odin.core.world.*
import kotlin.test.*

class WorldTest {
    private val c = Campaign("c", "Mundo")

    @Test fun moonsGoThroughTheirCycle() {
        val cal = CalendarDef.default().copy(moons = listOf("Selûn: 30", "Roja:8", "Vieja"))
        assertEquals(listOf(Moon("Selûn", 30), Moon("Roja", 8), Moon("Vieja", 30)), Sky.moons(cal))
        assertEquals(MoonPhase.NEW, Sky.phase(Moon("x", 30), 0)); assertEquals(MoonPhase.FULL, Sky.phase(Moon("x", 30), 15)); assertEquals(MoonPhase.FULL, Sky.phase(Moon("x", 30), -15))
        assertEquals(MoonPhase.entries.toList(), (0L..7L).map { Sky.phase(Moon("x", 8), it) })
        for (m in Sky.moons(cal)) assertEquals(10 * 2, (0L until m.cycle * 10L).count { Sky.turn(m, it) != null }, "una llena y una nueva por ciclo")
    }

    @Test fun weatherIsStableAndFollowsTheSeason() {
        val cal = CalendarDef.default()
        val winter = (0L..29L).map { Sky.weather(cal, "c", 0, it)!! }
        assertEquals(winter, (0L..29L).map { Sky.weather(cal, "c", 0, it)!! })
        assertTrue(winter.toSet().size > 4); assertTrue(winter.none { "calor" in it || "caluroso" in it }, winter.toString())
        assertTrue((180L..209L).none { "nieve" in Sky.weather(cal, "c", 6, it)!! })
        assertNull(Sky.weather(cal.copy(climate = Climate.NONE), "c", 0, 1))
    }

    @Test fun clocksMoveWithTheDaysAndComeBack() {
        val x = c.copy(clocks = listOf(Clock("a", "Ejército", 4, 3, everyDays = 1, outcome = "Llegan"), Clock("b", "Semanal", 6, everyDays = 7), Clock("m", "A mano")))
        val (after, full) = Threats.passDays(x, 1)
        assertEquals(listOf("a"), full.map { it.id }); assertEquals(0, after.clocks[2].filled); assertEquals(2, after.calendar.currentDay)
        assertEquals(x, Threats.passDays(after, -1).first)
        assertEquals(2, Threats.passDays(x, 14).first.clocks[1].filled)
        assertTrue(Threats.passDays(after, 1).second.isEmpty(), "solo avisa al llenarse")
    }

    @Test fun playersSeeOnlyPublicClocks() {
        val x = c.copy(clocks = listOf(Clock("a", "Oculto"), Clock("b", "A la vista", outcome = "Explota", public = true)), mysteries = listOf(Mystery("m", "Fue el alcalde")), timelines = listOf(Timeline("t", "Real"), Timeline("s", "Plan", secret = true)))
        for (v in listOf(CampaignApi.view(x, Audience.MESA), TableView.mask(x))) {
            assertEquals(listOf("A la vista" to ""), v.clocks.map { it.name to it.outcome }); assertTrue(v.mysteries.isEmpty()); assertEquals(listOf("Real"), v.timelines.map { it.name })
        }
    }

    @Test fun deletingAnEntryFreesClocksAndClues() {
        val x = c.copy(entries = listOf(Entry("e", Category.FACTION, "Culto")), clocks = listOf(Clock("a", "x", entryId = "e")), mysteries = listOf(Mystery("m", "y", listOf(Clue("p", "z", "e")))))
        val y = CampaignOps.deleteEntry(x, "e", 1)
        assertNull(y.clocks[0].entryId); assertNull(y.mysteries[0].clues[0].entryId)
    }

    private fun item(id: String, date: String) = TimelineItem(id, id, date)

    @Test fun lanesAlignYearsAndBranches() {
        assertEquals(listOf(1492, 1492, -300, -50, 3, null), listOf("3 de Brotes, 1492", "1,492 DA", "300 a. C.", "-50", "Año 3", "Hace mucho").map(TimelineLanes::year))
        val main = Timeline("m", "Historia", listOf(Era("1", "Antes", listOf(item("a", "100"), item("b", ""), item("c", "300")))))
        val side = Timeline("s", "Reino", listOf(Era("2", "x", listOf(item("d", "200"), item("e", "300"), item("f", "300")))))
        val branch = Timeline("r", "Y si", listOf(Era("3", "y", listOf(item("g", ""), item("h", "300")))), branchOf = "m", branchAt = "a")
        val lanes = TimelineLanes.layout(listOf(main, side, branch))
        assertEquals(listOf("m", "r", "s"), lanes.map { it.timeline.id }); assertEquals(0, lanes[1].parent); assertEquals(0, lanes[1].fork)
        val at = lanes.flatMap { it.items }.associate { it.item.id to it.column }
        assertEquals(mapOf("a" to 0, "b" to 1, "g" to 1, "d" to 2, "c" to 3, "h" to 3, "e" to 3, "f" to 4), at)
        // Dos ramas que se apuntan entre sí no se pierden ni se ciclan.
        assertEquals(2, TimelineLanes.layout(listOf(main.copy(branchOf = "s"), side.copy(branchOf = "m"))).size)
    }

    @Test fun familyTreeSortsGenerations() {
        fun p(id: String, fam: String? = "f") = Entry(id, Category.CHARACTER, id, familyId = fam)
        fun r(a: String, b: String, label: String, kind: RelationKind = RelationKind.FAMILY) = Relation("$a$b", a, b, kind, label)
        val x = c.copy(
            entries = listOf(Entry("f", Category.FAMILY, "Casa"), p("nieta"), p("hijo"), p("abuela"), p("tia"), p("nuera", null), p("lejano", null), p("solo")),
            relations = listOf(r("hijo", "nieta", "Padre e hijo"), r("abuela", "hijo", "Padre o madre de"), r("abuela", "tia", "Madre e hija"), r("hijo", "nuera", "Esposos", RelationKind.ROMANCE), r("nieta", "nuera", "Hija de"), r("nuera", "lejano", "Hermanos"), r("tia", "abuela", "Amigas", RelationKind.FRIEND)),
        )
        val t = FamilyTree.of(x, "f")
        assertEquals(listOf(listOf("abuela", "solo"), listOf("hijo", "nuera", "tia"), listOf("nieta")), t.generations.map { g -> g.map { it.id } })
        assertEquals(setOf("hijo" to "nieta", "nuera" to "nieta", "abuela" to "hijo", "abuela" to "tia"), t.parents.toSet())
        for (k in Kin.entries) assertEquals(k, FamilyTree.read(Relation("r", "a", "b", k.kind, k.label))?.kin)
    }

    @Test fun glossaryGroupsByLetterWithoutAccents() {
        val x = c.copy(entries = listOf(Entry("1", Category.NOTE, "Éter", tags = listOf("glosario")), Entry("2", Category.PLACE, "Elba", summary = "Isla"), Entry("3", Category.PLACE, "Zar"), Entry("4", Category.NOTE, "3 lunas", tags = listOf("Glosario"))))
        assertEquals(mapOf('#' to listOf("4"), 'E' to listOf("2", "1")), Glossary.of(x, "", true).mapValues { g -> g.value.map { it.id } })
        assertEquals(listOf("1"), Glossary.of(x, "eter", false).values.flatten().map { it.id })
    }
}

class MapsTest {
    private val town = WorldMap("t", "Pueblo", "imagenes/t.png", listOf(MapPin("1", .5f, .5f, mapId = "c0", secret = false, note = "ojo", entryId = "e"), MapPin("2", .1f, .1f, PinKind.TRAP)), route = listOf(MapPoint(0f, 0f), MapPoint(1f, 0f), MapPoint(1f, 1f)), across = 10f, public = true)
    private val cellar = WorldMap("c0", "Cripta", "imagenes/c.png"); private val lower = WorldMap("c1", "Cripta honda", "imagenes/d.png", floorOf = "c0", floor = -1)
    private val c = Campaign("c", "x", entries = listOf(Entry("e", Category.PLACE, "Pozo", isPrivate = true)), maps = listOf(town, cellar, lower))

    @Test fun floorsPortalsAndDistance() {
        assertEquals(listOf("c1", "c0"), Maps.floors(c, cellar).map { it.id }); assertEquals(Maps.floors(c, cellar), Maps.floors(c, lower)); assertTrue(Maps.floors(c, town).isEmpty())
        assertEquals(listOf("t"), Maps.above(c, lower).map { it.id })
        assertEquals(15f, Maps.distance(town, .5f)); assertNull(Maps.distance(cellar, 1f))
        val x = Maps.delete(c, "c0"); assertNull(x.maps[0].pins[0].mapId); assertNull(x.maps[1].floorOf)
    }

    @Test fun playersGetOnlyWhatIsPublic() {
        for (v in listOf(CampaignApi.view(c, Audience.MESA), TableView.mask(c))) {
            val p = v.maps.single().pins.single()
            assertEquals("1", p.id); assertEquals("", p.note); assertNull(p.mapId, "no delata un mapa escondido"); assertNull(p.entryId)
        }
        assertNull(CampaignOps.deleteEntry(c, "e", 1).maps[0].pins[0].entryId)
    }
}
