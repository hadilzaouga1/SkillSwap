package com.skillswap.mobile

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import com.skillswap.mobile.data.Api
import com.skillswap.mobile.data.Competence
import com.skillswap.mobile.vm.ModerationViewModel
import com.skillswap.mobile.data.*
import com.skillswap.mobile.vm.ROLES_MODERATION
import com.skillswap.mobile.vm.decouperInterets

@OptIn(ExperimentalCoroutinesApi::class)
class ModerationViewModelTest {
    private val api = mockk<Api>()
    private fun sg(id: Long) = Signalement(id, 3, "COMPETENCE", 5, "SPAM", "pub")
    private fun c(id: Long) = Competence(id = id, titre = "Cours $id", statutValidation = "EN_ATTENTE")

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        coEvery { api.competencesAModerer("EN_ATTENTE") } returns listOf(c(1), c(2))
        coEvery { api.signalements("OPEN") } returns listOf(sg(7), sg(8))
    }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun `charge les competences en attente`() {
        assertEquals(listOf(1L, 2L), ModerationViewModel(api).etat.value.aValider.map { it.id })
    }

    @Test fun `valider retire la competence de la liste`() {
        coEvery { api.validerCompetence(1) } returns c(1).copy(statutValidation = "VALIDEE")
        val vm = ModerationViewModel(api)
        vm.valider(c(1))
        assertEquals(listOf(2L), vm.etat.value.aValider.map { it.id })
        coVerify { api.validerCompetence(1) }
    }

    @Test fun `refuser retire la competence de la liste`() {
        coEvery { api.refuserCompetence(2) } returns c(2).copy(statutValidation = "REFUSEE")
        val vm = ModerationViewModel(api)
        vm.refuser(c(2))
        assertEquals(listOf(1L), vm.etat.value.aValider.map { it.id })
    }

    @Test fun `seuls moderateur et admin moderent`() {
        assertTrue("MODERATEUR" in ROLES_MODERATION && "ADMIN" in ROLES_MODERATION)
        assertFalse("ETUDIANT" in ROLES_MODERATION)
    }

    @Test fun `traiter un signalement exige une note puis le retire de la liste`() {
        coEvery { api.traiterSignalement(7, any()) } returns sg(7).copy(status = "RESOLVED")
        val vm = ModerationViewModel(api)
        vm.traiter(sg(7), "ACTION", " ")
        assertEquals(2, vm.etat.value.signalements.size)
        assertNotNull(vm.etat.value.erreur)
        vm.traiter(sg(7), "ACTION", "Contenu retiré")
        assertEquals(listOf(8L), vm.etat.value.signalements.map { it.id })
        coVerify { api.traiterSignalement(7, DecisionRequest("ACTION", "Contenu retiré")) }
    }

    @Test fun `analyser conserve la pre-analyse IA du signalement`() {
        coEvery { api.analyserSignalement(any()) } returns AnalyseSignalement(priority = "HAUTE", summary = "x")
        val vm = ModerationViewModel(api)
        vm.analyser(sg(8))
        assertEquals("HAUTE", vm.etat.value.analyses[8L]?.priority)
    }

    @Test fun `decouper les interets ignore les mots trop courts et les doublons`() {
        assertEquals(listOf("java", "guitare"), decouperInterets(" java, guitare ; a, java"))
        assertTrue(decouperInterets("").isEmpty())
    }
}
