package com.skillswap.mobile.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import com.skillswap.mobile.data.*

/** Rôles autorisés à modérer (le backend refait la vérification : 403 sinon). */
val ROLES_MODERATION = setOf("MODERATEUR", "ADMIN")

data class ModerationEtat(
    val aValider: List<Competence> = emptyList(),
    val signalements: List<Signalement> = emptyList(),
    val analyses: Map<Long, AnalyseSignalement> = emptyMap(),
    val enChargement: Boolean = true,
    val erreur: String? = null,
    val message: String? = null,
)

/** US20 : un modérateur valide ou refuse les compétences publiées (skill-service). */
class ModerationViewModel(private val api: Api) : ViewModel() {
    private val _etat = MutableStateFlow(ModerationEtat())
    val etat: StateFlow<ModerationEtat> = _etat.asStateFlow()

    init { charger() }

    fun charger() {
        viewModelScope.launch {
            _etat.update { it.copy(enChargement = true, erreur = null) }
            try {
                val l = api.competencesAModerer("EN_ATTENTE")
                val sg = api.signalements("OPEN")
                _etat.update { it.copy(aValider = l, signalements = sg) }
            } catch (e: Exception) {
                _etat.update { it.copy(erreur = e.messageUtilisateur()) }
            }
            _etat.update { it.copy(enChargement = false) }
        }
    }

    fun valider(c: Competence) = decider(c, "validée") { api.validerCompetence(c.id) }
    fun refuser(c: Competence) = decider(c, "refusée") { api.refuserCompetence(c.id) }

    /** US21 / US22 : traite un signalement ou un litige (une note de décision est obligatoire). */
    fun traiter(s: Signalement, decision: String, note: String) {
        if (note.trim().length < 3) { _etat.update { it.copy(erreur = "Ajoutez une note de décision.") }; return }
        viewModelScope.launch {
            try {
                api.traiterSignalement(s.id, DecisionRequest(decision, note.trim()))
                _etat.update { e -> e.copy(signalements = e.signalements.filter { it.id != s.id }, message = "Signalement traité.", erreur = null) }
            } catch (e: Exception) {
                _etat.update { it.copy(erreur = e.messageUtilisateur(), message = null) }
            }
        }
    }

    /** US30 : pré-analyse IA (indicative) d'un signalement. */
    fun analyser(s: Signalement) {
        viewModelScope.launch {
            try {
                val a = api.analyserSignalement(AnalyseSignalementRequest(s.reason, s.details, s.targetType))
                _etat.update { it.copy(analyses = it.analyses + (s.id to a)) }
            } catch (e: Exception) {
                _etat.update { it.copy(erreur = e.messageUtilisateur()) }
            }
        }
    }

    private fun decider(c: Competence, verbe: String, appel: suspend () -> Competence) {
        viewModelScope.launch {
            try {
                appel()
                _etat.update { e -> e.copy(aValider = e.aValider.filter { it.id != c.id }, message = "« ${c.titre} » $verbe.", erreur = null) }
            } catch (e: Exception) {
                _etat.update { it.copy(erreur = e.messageUtilisateur(), message = null) }
            }
        }
    }
}
