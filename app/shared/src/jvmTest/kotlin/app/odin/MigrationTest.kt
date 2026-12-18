package app.odin

import app.odin.core.Campaign
import app.odin.core.Inventory
import app.odin.core.SampleCampaign
import app.odin.data.FolderCampaignStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MigrationTest {
    private val root: File = Files.createTempDirectory("campanas").toFile()
    private val legacyFormat = Json { prettyPrint = true; encodeDefaults = true }

    /** Lo que guardaba la v0.0.2: la campaña entera en un JSON. */
    private fun legacyJson(c: Campaign) = legacyFormat.encodeToString(Campaign.serializer(), c.copy(version = 1))

    private fun oldCampaign(portrait: String?): Campaign {
        val v = SampleCampaign.build("Vieja", 1L)
        return v.copy(entries = v.entries.mapIndexed { i, e -> if (i == 0) e.copy(portraitPath = portrait) else e })
    }

    @Test
    fun legacyFileIsMigratedOnStart() {
        val img = File(root.parentFile, "retrato fuera ${System.nanoTime()}.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val c = oldCampaign(img.path)
        File(root, "${c.id}.json").writeText(legacyJson(c))
        val s = FolderCampaignStore(root)
        val loaded = s.load(c.id)!!
        assertEquals(5, loaded.version)
        val rel = loaded.entries[0].portraitPath!!
        assertTrue(rel.startsWith("imagenes/"), rel)
        assertContentEquals(byteArrayOf(1, 2, 3), File(s.absolutePath(c.id, rel)).readBytes())
        assertTrue(File(root, "${c.id}.json.v1").exists())
        assertFalse(File(root, "${c.id}.json").exists())
        assertEquals(c.entries.size, loaded.entries.size)
    }

    @Test
    fun missingPortraitBecomesNull() {
        val c = oldCampaign("/no/existe/retrato.png")
        File(root, "${c.id}.json").writeText(legacyJson(c))
        assertNull(FolderCampaignStore(root).load(c.id)!!.entries[0].portraitPath)
    }

    @Test
    fun importLegacyGivesNewIdWhenTaken() {
        val c = oldCampaign(null)
        val s = FolderCampaignStore(root)
        s.save(c)
        val imported = s.importLegacyJson(legacyJson(c))
        assertNotEquals(c.id, imported.id)
        assertTrue(imported.name.endsWith(" (importada)"))
        assertEquals(2, s.list().size)
    }

    @Test
    fun interruptedMigrationIsRetried() {
        val c = oldCampaign(null)
        File(root, "${c.id}.json").writeText(legacyJson(c))
        File(root, "${c.id}.migrando/fichas").mkdirs()
        File(root, "${c.id}.migrando/fichas/a-medias.json").writeText("{ roto")
        val loaded = FolderCampaignStore(root).load(c.id)!!
        assertEquals(c.entries.size, loaded.entries.size)
        assertFalse(File(root, "${c.id}.migrando").exists())
    }

    @Test
    fun migrationFinishedButNotRenamedIsCompleted() {
        val c = oldCampaign(null)
        FolderCampaignStore(root).save(c) // la carpeta ya quedó migrada…
        File(root, "${c.id}.json").writeText(legacyJson(c)) // …pero el original no alcanzó a renombrarse
        val s = FolderCampaignStore(root)
        assertTrue(File(root, "${c.id}.json.v1").exists())
        assertFalse(File(root, "${c.id}.json").exists())
        assertEquals(1, s.list().count { it.id == c.id })
    }

    /** Una campaña guardada por la v0.1.0: sus fichas no traen `player` ni `inventory`. */
    @Test
    fun campaignFromV010OpensWithEmptyInventories() {
        val c = SampleCampaign.build("De la 0.1.0", 1L)
        FolderCampaignStore(root).save(c)
        val fichas = File(root, "${c.id}/fichas").listFiles()!!
        for (f in fichas) {
            val obj = Json.parseToJsonElement(f.readText()).jsonObject
            f.writeText(JsonObject(obj - "player" - "inventory").toString())
        }
        assertTrue(fichas.none { "inventory" in it.readText() })
        val s = FolderCampaignStore(root)
        val loaded = s.load(c.id)!!
        assertEquals(c.entries.size, loaded.entries.size)
        assertTrue(loaded.entries.all { it.inventory == Inventory() && it.player == null })
        assertEquals(5, loaded.version)
        assertTrue(s.lastWarnings.isEmpty(), s.lastWarnings.toString())
    }

    /** Una carpeta guardada por la v0.2.0: `relaciones.json` con el formato viejo (type, role, attitude). */
    @Test
    fun campaignFromV020OpensWithItsRelationsUpgraded() {
        val c = SampleCampaign.build("De la 0.2.0", 1L)
        val s0 = FolderCampaignStore(root)
        s0.save(c)
        val a = c.entries[0].id
        val b = c.entries[1].id
        File(root, "${c.id}/relaciones.json").writeText(
            """[{"id":"r_old","sourceId":"$a","targetId":"$b","type":"FRIEND","role":"Mentor","reciprocalRole":"Alumna","attitude":50,"note":"n","secret":false},
               {"sourceId":"$a"}]""",
        )
        val s = FolderCampaignStore(root)
        val loaded = s.load(c.id)!!
        // Mentor/Alumna: dos flechas, una de cada lado.
        assertEquals(listOf("Mentor", "Alumna"), loaded.relations.map { it.label })
        assertTrue(loaded.relations.all { it.level == 3 && !it.mutual })
        assertTrue(s.lastWarnings.any { "relación" in it }, s.lastWarnings.toString())
        assertTrue("\"mutual\"" in File(root, "${c.id}/relaciones.json").readText()) // ya quedó escrita en el formato nuevo
    }

    /** Carpeta que la app de prueba de la etapa 2 alcanzó a reescribir con relaciones de dos lados. */
    @Test
    fun campaignWithTwoSidedDraftRelationsOpens() {
        val c = SampleCampaign.build("Borrador", 1L)
        FolderCampaignStore(root).save(c)
        val a = c.entries[0].id
        val b = c.entries[1].id
        File(root, "${c.id}/relaciones.json").writeText(
            """[{"id":"r1","sourceId":"$a","targetId":"$b","source":{"kind":"ALLY","level":3,"label":"Jefe"},"target":{"kind":"ALLY","level":3,"label":"Secuaz"}},
               {"id":"r2","sourceId":"$b","targetId":"$a","source":{"kind":"FRIEND","level":2,"label":""},"target":{"kind":null,"level":1,"label":""}}]""",
        )
        val s = FolderCampaignStore(root)
        val loaded = s.load(c.id)!!
        // r1 da dos flechas; r2 choca con la flecha Secuaz (de b hacia a) y pasa a su nota.
        assertEquals(2, loaded.relations.size, loaded.relations.toString())
        assertEquals("Jefe", loaded.relations.single { it.sourceId == a }.label)
        assertTrue("También: Amigo" in loaded.relations.single { it.sourceId == b }.note)
        assertTrue(s.lastWarnings.isEmpty(), s.lastWarnings.toString())
    }

    @Test
    fun legacyJsonWithOldRelationsImports() {
        val v = SampleCampaign.build("Vieja", 1L)
        val a = v.entries[0].id
        val b = v.entries[1].id
        val text = legacyJson(v.copy(relations = emptyList())).replace("\"relations\": []",
            "\"relations\": [{\"id\":\"r1\",\"sourceId\":\"$a\",\"targetId\":\"$b\",\"type\":\"ENEMY\",\"attitude\":-100}]")
        val c = FolderCampaignStore(root).importLegacyJson(text)
        assertEquals(app.odin.core.RelationKind.NEMESIS, c.relations.single().kind)
    }

    /** Una campaña v4 guardaba el sistema como enum; al abrirla pasa a v5 con el id de la plantilla. */
    @Test
    fun campaignV4GetsItsSystemId() {
        val c = SampleCampaign.build("De la 0.3.1", 1L)
        val pf2 = c.copy(id = c.id + "-pf2", name = "Con PF2", system = app.odin.core.GameSystem.PF2, systemId = "", version = 4)
        FolderCampaignStore(root).apply { save(c.copy(systemId = "", version = 4)); save(pf2) }
        val s = FolderCampaignStore(root)
        val five = s.load(c.id)!!
        assertEquals(5, five.version)
        assertEquals("dnd5e-2014", five.systemId)
        assertTrue(s.lastWarnings.isEmpty(), s.lastWarnings.toString())
        val other = s.load(pf2.id)!!
        assertEquals("dnd5e-2014", other.systemId)
        assertTrue(s.lastWarnings.any { "Pathfinder 2" in it }, s.lastWarnings.toString())
    }
}
