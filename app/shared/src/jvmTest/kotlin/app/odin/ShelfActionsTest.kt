package app.odin

import app.odin.core.AppSettings
import app.odin.core.CampaignStatus
import app.odin.ui.AppState
import app.odin.ui.CampaignForm
import app.odin.ui.SUMMARY_MAX
import app.odin.ui.coverImage
import app.odin.ui.createCampaign
import app.odin.ui.restoreCampaign
import app.odin.ui.trashCampaign
import app.odin.ui.updateCampaignDetails
import app.odin.ui.updateOpenCampaignDetails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShelfActionsTest {
    private val repo = FakeRepo()
    private val st = AppState(repo, FakePlatform(), CoroutineScope(Dispatchers.Unconfined), AppSettings())

    @Test
    fun createFromFormStaysOnShelfAndSelects() {
        st.createCampaign(CampaignForm(name = "  Ecos del pasado ", status = CampaignStatus.PAUSED, summary = "x".repeat(400)))
        val c = repo.saved.values.single()
        assertEquals("Ecos del pasado", c.name)
        assertEquals(CampaignStatus.PAUSED, c.status)
        assertEquals(SUMMARY_MAX, c.summary.length)
        assertEquals(c.id, st.shelfSelectedId)
        assertNull(st.campaign) // se queda en la repisa
        assertEquals(listOf(c.id), st.campaigns.map { it.id })
    }

    @Test
    fun formIsInvalidWithBlankName() {
        assertFalse(CampaignForm(name = "   ").isValid)
        st.createCampaign(CampaignForm(name = " "))
        assertTrue(repo.saved.isEmpty())
    }

    @Test
    fun coverChangedTwiceKeepsOnlyTheNewestAndUsesNewNames() {
        st.createCampaign(CampaignForm(name = "Con carátula", newCover = byteArrayOf(1)))
        val c = repo.saved.values.single()
        val first = c.coverPath!!
        Thread.sleep(3)
        assertTrue(st.updateCampaignDetails(c.id, CampaignForm.of(c).copy(newCover = byteArrayOf(2))))
        val second = repo.saved.getValue(c.id).coverPath!!
        Thread.sleep(3)
        st.updateCampaignDetails(c.id, CampaignForm.of(c).copy(removeCover = true))
        Thread.sleep(3)
        st.updateCampaignDetails(c.id, CampaignForm.of(c).copy(newCover = byteArrayOf(3)))
        val third = repo.saved.getValue(c.id).coverPath!!
        assertEquals(3, setOf(first, second, third).size) // nunca se repite el nombre (la caché no enseña la vieja)
        assertEquals(listOf(first, second), repo.deletedFiles)
    }

    @Test
    fun failedSaveKeepsDialogOpenAndSavesNothing() {
        repo.failSave = true
        assertFalse(st.createCampaign(CampaignForm(name = "No se guarda")))
        assertTrue(repo.saved.isEmpty())
        assertNull(st.shelfSelectedId)
    }

    @Test
    fun failedCoverStillSavesCampaignOnce() {
        repo.failStore = true
        assertTrue(st.createCampaign(CampaignForm(name = "Sin carátula al final", newCover = byteArrayOf(1))))
        val c = repo.saved.values.single()
        assertNull(c.coverPath)
        assertEquals(listOf(c.id), st.campaigns.map { it.id }) // sale en la repisa: no se vuelve a crear
    }

    @Test
    fun coverImageNullWhenFileMissing() {
        st.createCampaign(CampaignForm(name = "Sin archivo", newCover = byteArrayOf(1)))
        assertNull(st.coverImage(repo.saved.values.single())) // FakePlatform no puede leer la imagen
    }

    @Test
    fun trashAndRestoreUpdateShelf() {
        st.createCampaign(CampaignForm(name = "A la papelera"))
        val id = st.shelfSelectedId!!
        st.trashCampaign(id)
        assertTrue(st.campaigns.isEmpty())
        assertNull(st.shelfSelectedId)
        assertEquals(1, st.trashed.size)
        st.restoreCampaign(st.trashed.single().trashId)
        assertEquals(listOf(id), st.campaigns.map { it.id })
        assertTrue(st.trashed.isEmpty())
    }
}

class CampaignInfoTest {
    @Test
    fun editOpenCampaignGoesThroughHistoryAndTableViewBlocks() {
        val st = stateWithSample()
        val before = st.campaign!!
        assertTrue(st.updateOpenCampaignDetails(CampaignForm.of(before).copy(description = "**Nueva**", status = CampaignStatus.FINISHED)))
        assertEquals("**Nueva**", st.campaign!!.description)
        assertEquals(CampaignStatus.FINISHED, st.campaign!!.status)
        st.undoLast()
        assertEquals(before.description, st.campaign!!.description)
        st.toggleTableView()
        assertFalse(st.updateOpenCampaignDetails(CampaignForm.of(before).copy(description = "no")))
    }

    @Test
    fun openingAnEntryClosesCampaignInfo() {
        val st = stateWithSample()
        st.campaignInfoOpen = true
        st.openEntryId = st.campaign!!.entries.first().id
        assertFalse(st.campaignInfoOpen)
    }
}
