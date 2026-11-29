package com.skillswap.mobile.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.skillswap.mobile.data.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PublicationViewModel(private val repo: Repository) : ViewModel() {
    private val _categories = MutableStateFlow<List<Categorie>>(emptyList())
    val categories: StateFlow<List<Categorie>> = _categories

    private val _enregistrement = MutableStateFlow(false)
    val enregistrement: StateFlow<Boolean> = _enregistrement

    private val _erreur = MutableStateFlow<String?>(null)
    val erreur: StateFlow<String?> = _erreur

    init { chargerCategories() }

    private fun chargerCategories() {
        viewModelScope.launch {
            try { _categories.value = repo.api.categories() }
            catch (e: Exception) { /* Gérer l'erreur discrètement */ }
        }
    }

    fun publier(titre: String, description: String, niveau: String, categorieId: Long, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _enregistrement.value = true
            _erreur.value = null
            try {
                repo.api.creerCompetence(CompetenceRequest(titre, description, niveau, categorieId))
                _enregistrement.value = false
                onSuccess()
            } catch (e: Exception) {
                _erreur.value = e.messageUtilisateur()
                _enregistrement.value = false
            }
        }
    }
}