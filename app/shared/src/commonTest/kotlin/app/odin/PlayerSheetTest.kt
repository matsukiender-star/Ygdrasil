package app.odin

import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.ClassLevel
import app.odin.core.Entry
import app.odin.core.PlayerOps
import app.odin.core.PlayerProfile
import app.odin.core.Proficiency
import app.odin.core.Skill
import app.odin.core.Spellcasting
import app.odin.core.StatBlock
import app.odin.core.Tags
import app.odin.core.classText
import app.odin.core.proficiency
import app.odin.core.skillTotal
import app.odin.core.totalLevel
import app.odin.core.withCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PlayerSheetTest {
    private val liriel = Entry("l", Category.PLAYER, "Liriel").withCategory(Category.PLAYER).copy(
        stats = StatBlock(abilities = mapOf("str" to 10, "dex" to 18, "con" to 12, "int" to 10, "wis" to 20, "cha" to 8)),
        player = PlayerProfile(
            classes = listOf(ClassLevel("Explorador", 2), ClassLevel("Druida", 5, "Círculo de la Luna")),
            skills = mapOf("percepcion" to Proficiency.PROFICIENT, "sigilo" to Proficiency.EXPERTISE),
            skillOverrides = mapOf("naturaleza" to 9),
            spellcasting = Spellcasting(slots = mapOf(1 to 4, 2 to 3)),
        ),
    )
    private val c = Campaign("c", "C", entries = listOf(liriel, Entry("v", Category.CHARACTER, "Varn", tags = listOf("Gremio", "mujeriego"))))

    @Test
    fun classesGiveLevelAndText() {
        assertEquals(7, liriel.player!!.totalLevel())
        assertEquals("Explorador 2 / Druida 5 (Círculo de la Luna)", liriel.player!!.classText())
    }

    @Test
    fun proficiencyBonusFollowsTotalLevelUnlessImported() {
        assertEquals(3, liriel.player!!.proficiency())
        assertEquals(2, PlayerProfile().proficiency())
        assertEquals(5, liriel.player!!.copy(proficiencyBonus = 5).proficiency())
    }

    @Test
    fun skillTotalsUseAbilityProficiencyAndOverrides() {
        assertEquals(8, liriel.skillTotal(Skill.PERCEPTION))   // SAB +5 + competencia 3
        assertEquals(10, liriel.skillTotal(Skill.STEALTH))     // DES +4 + pericia 6
        assertEquals(-1, liriel.skillTotal(Skill.PERSUASION))  // CAR −1
        assertEquals(9, liriel.skillTotal(Skill.NATURE))       // importado tal cual
        assertEquals(18, Skill.entries.size)
    }

    @Test
    fun spellSlotsAreSpentAndRecoveredOnALongRest() {
        var x = PlayerOps.useSlot(c, "l", 1, 10)
        x = PlayerOps.useSlot(x, "l", 1, 11)
        assertEquals(2, x.entries.single { it.id == "l" }.player!!.spellcasting!!.used[1])
        assertFailsWith<IllegalArgumentException> { PlayerOps.useSlot(PlayerOps.useSlot(x, "l", 1, 12).let { PlayerOps.useSlot(it, "l", 1, 13) }, "l", 1, 14) }
        assertFailsWith<IllegalArgumentException> { PlayerOps.useSlot(c, "l", 5, 10) }
        x = PlayerOps.restoreSlot(x, "l", 1, 15)
        assertEquals(1, x.entries.single { it.id == "l" }.player!!.spellcasting!!.used[1])
        assertEquals(emptyMap(), PlayerOps.longRest(x, "l", 16).entries.single { it.id == "l" }.player!!.spellcasting!!.used)
    }

    @Test
    fun tagSuggestionsComeFromTheWholeCampaign() {
        assertEquals(listOf("Gremio", "mujeriego"), Tags.all(c))
        assertEquals(listOf("mujeriego"), Tags.suggest(c, "MUJ", exclude = emptyList()))
        assertEquals(emptyList(), Tags.suggest(c, "muj", exclude = listOf("Mujeriego")))
        assertEquals(listOf("lobo", "Gremio"), Tags.add(listOf("lobo"), " gremio ", c))   // usa la forma ya existente
        assertEquals(listOf("lobo"), Tags.add(listOf("lobo"), "LOBO", c))                  // sin repetir
    }
}
