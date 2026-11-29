package com.skillswap.mobile.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import com.skillswap.mobile.data.*

data class RecoEtat(val liste: List<Recommandation> = emptyList(), val enChargement: Boolean = false, val vide: Boolean = false)

/** US29 : l'agent IA recommande des compétences selon les centres d'intérêt saisis. */
class RecommandationsViewModel(private val api: Api) : ViewModel() {
    private val _etat = MutableStateFlow(RecoEtat())
    val etat: StateFlow<RecoEtat> = _etat.asStateFlow()

    init { recommander("") }

    fun recommander(saisie: String) {
        viewModelScope.launch {
            _etat.update { it.copy(enChargement = true) }
            try {
                val r = api.recommandations(RecoRequest(decouperInterets(saisie))).recommendations
                _etat.value = RecoEtat(liste = r, vide = r.isEmpty())
            } catch (_: Exception) {
                _etat.value = RecoEtat()   // service IA indisponible : le bloc reste simplement vide
            }
        }
    }
}

/** « java, guitare » -> ["java", "guitare"] (2 caractères minimum, 8 au plus). */
fun decouperInterets(saisie: String): List<String> =
    saisie.split(',', ';').map { it.trim() }.filter { it.length >= 2 }.distinct().take(8)
