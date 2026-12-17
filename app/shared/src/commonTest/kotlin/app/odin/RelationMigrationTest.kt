package app.odin

import app.odin.core.Relation
import app.odin.core.RelationKind
import app.odin.core.RelationMigration
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RelationMigrationTest {
    private val json = Json { ignoreUnknownKeys = true }
    private fun up(old: String): List<Relation> =
        RelationMigration.upgrade(json.parseToJsonElement(old).jsonObject).map { json.decodeFromJsonElement(Relation.serializer(), it) }

    @Test
    fun upgradeTranslatesEveryOldType() {
        val table = mapOf("ALLY" to RelationKind.ALLY, "ENEMY" to RelationKind.ENEMY, "FAMILY" to RelationKind.FAMILY, "ROMANCE" to RelationKind.ROMANCE,
            "FRIEND" to RelationKind.FRIEND, "DEBT" to RelationKind.DEBT, "SECRET" to RelationKind.OTHER, "OTHER" to RelationKind.OTHER, "RARO" to RelationKind.OTHER)
        for ((old, kind) in table) {
            val r = up("""{"id":"r","sourceId":"a","targetId":"b","type":"$old"}""").single()
            assertEquals(kind, r.kind, old)
            assertTrue(r.mutual, old)
        }
        assertTrue(up("""{"id":"r","sourceId":"a","targetId":"b","type":"SECRET"}""").single().secret)
    }

    @Test
    fun attitudeBecomesLevel() {
        fun lvl(t: String, a: Int) = up("""{"id":"r","sourceId":"a","targetId":"b","type":"$t","attitude":$a}""").single()
        assertEquals(1, lvl("FRIEND", 0).level)
        assertEquals(3, lvl("FRIEND", 50).level)
        assertEquals(5, lvl("FRIEND", -100).level)
        assertEquals(RelationKind.NEMESIS, lvl("ENEMY", -100).kind)
        assertEquals(RelationKind.ENEMY, lvl("ENEMY", -69).kind)
    }

    @Test
    fun differentRolesBecomeTwoArrowsAndNoteStays() {
        val rs = up("""{"id":"r","sourceId":"a","targetId":"b","type":"FRIEND","role":"Mentor","reciprocalRole":"Alumna","note":"Desde niños","secret":true}""")
        assertEquals(2, rs.size)
        val (ab, ba) = rs
        assertEquals(listOf("a", "b", "Mentor", false), listOf(ab.sourceId, ab.targetId, ab.label, ab.mutual))
        assertEquals(listOf("b", "a", "Alumna", false), listOf(ba.sourceId, ba.targetId, ba.label, ba.mutual))
        assertTrue(rs.all { it.note == "Desde niños" && it.secret })
        assertEquals(setOf("r", "r_b"), rs.map { it.id }.toSet())
    }

    @Test
    fun sameOrBlankRolesBecomeOneMutual() {
        val r = up("""{"id":"r","sourceId":"a","targetId":"b","type":"ALLY","role":"Socios","reciprocalRole":"Socios"}""").single()
        assertTrue(r.mutual); assertEquals("Socios", r.label)
        assertEquals("Mentor", up("""{"id":"r","sourceId":"a","targetId":"b","type":"FRIEND","role":"","reciprocalRole":"Mentor"}""").single().label)
    }

    @Test
    fun twoSidedDraftConverts() {
        // Un lado sin definir: una flecha desde el lado definido.
        val one = up("""{"id":"r","sourceId":"a","targetId":"b","source":{"kind":null,"level":1,"label":""},"target":{"kind":"ENEMY","level":4,"label":"Rival"}}""").single()
        assertEquals(listOf("b", "a", RelationKind.ENEMY, 4, false), listOf(one.sourceId, one.targetId, one.kind, one.level, one.mutual))
        // Lados distintos: dos flechas.
        val two = up("""{"id":"r","sourceId":"a","targetId":"b","source":{"kind":"ALLY","level":3,"label":"Jefe"},"target":{"kind":"ALLY","level":3,"label":"Secuaz"}}""")
        assertEquals(listOf("Jefe", "Secuaz"), two.map { it.label })
        // Lados iguales: una mutua con el nivel mayor.
        val m = up("""{"id":"r","sourceId":"a","targetId":"b","source":{"kind":"FRIEND","level":2,"label":"Compañeros"},"target":{"kind":"FRIEND","level":4,"label":"Compañeros"}}""").single()
        assertTrue(m.mutual); assertEquals(4, m.level)
    }

    @Test
    fun currentFormatPassesUntouchedAndBrokenOnesFail() {
        val r = up("""{"id":"r","sourceId":"a","targetId":"b","kind":"ENEMY","label":"Rival","level":4,"mutual":false}""").single()
        assertEquals("Rival", r.label); assertFalse(r.mutual)
        assertFails { up("""{"sourceId":"a"}""") }
    }
}
