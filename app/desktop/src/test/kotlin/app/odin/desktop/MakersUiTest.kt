package app.odin.desktop

import androidx.compose.ui.test.*
import app.odin.core.*
import app.odin.ui.App
import app.odin.ui.Tab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Generadores nuevos, la tienda que cobra y el Dado de Caras Infinitas. */
@OptIn(ExperimentalTestApi::class)
class MakersUiTest {
    private val ana = Entry("p", Category.PLAYER, "Ana", inventory = Inventory(money = mapOf("Oro" to 10))).withCategory(Category.PLAYER)
    private val shop = Entry("s", Category.SHOP, "La Forja", inventory = Inventory(listOf(InventoryItem("i", "Daga", 3, profile = ItemProfile(price = "2 po")), InventoryItem("k", "Clavos", 20, profile = ItemProfile(price = "5 pc")))))

    @Test fun generatorsSaveToTheCampaign() = runDesktopComposeUiTest(1280, 900) {
        val s = uiState(Campaign(id = "c1", name = "Prueba", entries = listOf(ana)))
        s.tab = Tab.GENERATORS
        setContent { App(s) }
        onNodeWithText("Nombres").performClick(); waitForIdle(); s.toast = null; shot("nombres")
        onNodeWithText("Poblaciones").performClick(); onNodeWithText("Tirar").performClick(); waitForIdle(); shot("poblacion")
        onNodeWithText("Guardar como lugar").performScrollTo().performClick(); waitForIdle()
        assertTrue(s.campaign!!.entries.any { it.category == Category.PLACE }); assertTrue(s.campaign!!.entries.any { it.category == Category.SHOP })
        s.openEntryId = null; s.toast = null
        onNodeWithText("Tesoros").performClick(); onNodeWithText("Tirar").performClick(); waitForIdle(); shot("tesoro")
    }

    @Test fun theShopChargesAndTheSecretDieWakes() = runDesktopComposeUiTest(1280, 900) {
        val s = uiState(Campaign(id = "c1", name = "Prueba", entries = listOf(ana, shop)))
        s.tab = Tab.NPCS; s.openEntryId = "s"
        setContent { App(s) }
        onNodeWithText("Comprar o vender").performClick()
        onNodeWithContentDescription("Uno más de Daga").performClick()
        waitForIdle()
        // El aviso de la Daga queda encima: un ratón de verdad se mueve antes de hacer clic, y con eso se quita.
        onNodeWithContentDescription("Uno más de Clavos").performMouseInput { moveTo(center) }; waitForIdle()
        onNodeWithContentDescription("Uno más de Clavos").performClick()
        waitForIdle(); s.toast = null; shot("tienda")
        onNodeWithText("Comprar").performClick(); waitForIdle()
        assertEquals(1000L - 205, Money.worth(s.campaign!!, s.entry("p")!!.inventory))
        onNodeWithText("Cerrar").performClick(); s.openEntryId = null; s.diceRollerOpen = true; waitForIdle()
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isPopup()))[0].performTextReplacement("infinito")
        onNodeWithText("Tirar").performClick(); waitForIdle(); shot("dado-aviso")
        onNodeWithText("Despertarlo").performClick(); waitForIdle(); shot("dado")
        onNodeWithText("Que pase").performClick(); waitForIdle()
        assertTrue(s.campaign!!.infiniteDie); assertTrue(s.campaign!!.entries.any { it.category == Category.NOTE })
    }
}
