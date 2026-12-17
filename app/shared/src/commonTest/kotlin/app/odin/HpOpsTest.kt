package app.odin

import app.odin.core.Entry
import app.odin.core.StatBlock
import app.odin.core.applyDamage
import app.odin.core.applyHeal
import app.odin.core.effectiveHp
import app.odin.core.toggleCondition
import app.odin.core.withTempHp
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HpOpsTest {
    @Test
    fun damageConsumesTempHpFirstAndHealCapsAtMax() {
        val base = StatBlock(hitPoints = 30).withTempHp(5)
        val afterSmall = base.applyDamage(3)
        assertEquals(30, afterSmall.effectiveHp())
        assertEquals(2, afterSmall.tempHp)

        val afterBig = afterSmall.applyDamage(12)
        assertEquals(20, afterBig.effectiveHp())
        assertEquals(0, afterBig.tempHp)

        val healed = afterBig.applyHeal(50)
        assertEquals(30, healed.effectiveHp())

        val lethal = healed.applyDamage(100)
        assertEquals(0, lethal.effectiveHp())
    }

    @Test
    fun conditionsToggleAndOldEntryDeserializesWithoutNewFields() {
        val s1 = StatBlock(hitPoints = 20).toggleCondition("Envenenado").toggleCondition("Aturdido")
        assertEquals(setOf("Envenenado", "Aturdido"), s1.conditions)
        val s2 = s1.toggleCondition("Envenenado")
        assertEquals(setOf("Aturdido"), s2.conditions)

        // Ficha vieja (JSON sin currentHp, tempHp, conditions ni hpNotes).
        val oldJson = """{"id":"e_old","category":"CHARACTER","name":"Guardia viejo","stats":{"armorClass":14,"hitPoints":22,"speed":"30 pies"}}"""
        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString(Entry.serializer(), oldJson)
        val stats = decoded.stats!!
        assertNull(stats.currentHp)
        assertEquals(22, stats.effectiveHp())
        assertEquals(0, stats.tempHp)
        assertTrue(stats.conditions.isEmpty())
        assertEquals("", stats.hpNotes)
    }
}
