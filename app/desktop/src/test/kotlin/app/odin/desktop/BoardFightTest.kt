package app.odin.desktop

import app.odin.core.Campaign
import app.odin.core.StatBlock
import app.odin.core.combat.Combat
import app.odin.core.combat.Combatant
import app.odin.core.combat.boardFight
import app.odin.core.combat.sizeCells
import app.odin.core.combat.speedFeet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class BoardFightTest {
    @Test fun speedsAndSizes() {
        assertEquals(30, speedFeet("30 pies, volar 60 pies")); assertEquals(30, speedFeet("9 m")); assertEquals(40, speedFeet("12 metros")); assertEquals(30, speedFeet(""))
        assertEquals(listOf(1, 2, 3, 4), listOf("Mediano", "Grande", "Enorme", "Gargantuesco").map(::sizeCells))
    }

    @Test fun fightWithoutLair() {
        val ogre = Combatant("o1", "Ogro", stats = StatBlock(hitPoints = 59, currentHp = 20, speed = "40 pies", size = "Grande", conditions = setOf("Derribado")), hidden = true)
        val f = Campaign(id = "c", name = "C").boardFight(Combat("p", "Puente", listOf(Combatant("g", "Guarida", lair = true), ogre), round = 1, turn = "o1"))
        assertEquals("o1", f.active)
        val t = f.tokens.single()
        assertEquals(listOf(20, 59, 40, 2), listOf(t.hp, t.max, t.speed, t.size)); assertEquals(true, t.hidden); assertEquals(false, t.pc); assertEquals(listOf("Derribado"), t.marks)
    }

    /** Todo lo que pide la página tiene que venir empacado. */
    @Test fun pageFilesAreBundled() {
        fun read(name: String) = assertNotNull(javaClass.getResourceAsStream("/tablero/$name"), name).use { it.readBytes().decodeToString() }
        read("index.html"); read("LICENCIA-three.txt")
        for (f in listOf("main.js", "scene.js", "tools.js", "link.js", "three.module.js", "MapControls.js", "loaders/GLTFLoader.js"))
            Regex("""(?:from\s*|import\()['"](\.{1,2}/[^'"]+)['"]""").findAll(read(f)).forEach { m -> read(java.net.URI(f).resolve(m.groupValues[1]).path) }
    }
}
