package com.skillswap.mobile.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import com.skillswap.mobile.data.*

data class SignalerEtat(val enCours: Boolean = false, val envoye: Boolean = false, val erreur: String? = null)

/** US19 : signaler un contenu ; US22 : ouvrir un litige sur un échange (cible ECHANGE). */
class SignalerViewModel(private val api: Api) : ViewModel() {
    private val _etat = MutableStateFlow(SignalerEtat())
    val etat: StateFlow<SignalerEtat> = _etat.asStateFlow()

    fun envoyer(cible: String, id: Long, motif: String, details: String) {
        viewModelScope.launch {
            _etat.value = SignalerEtat(enCours = true)
            _etat.value = try {
                api.signaler(SignalementRequest(cible, id, motif, details.trim().ifBlank { null }))
                SignalerEtat(envoye = true)
            } catch (e: Exception) { SignalerEtat(erreur = e.messageUtilisateur()) }
        }
    }
    fun reinitialiser() { _etat.value = SignalerEtat() }
}
