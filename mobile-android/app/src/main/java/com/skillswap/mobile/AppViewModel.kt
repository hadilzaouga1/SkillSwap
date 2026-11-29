package com.skillswap.mobile

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val auth = AuthManager(app)
    private val api = ApiFactory.create(auth)
    private val store = SeanceStore(app)

    var loggedIn by mutableStateOf(auth.isAuthorized); private set
    var authMessage by mutableStateOf<String?>(null)
    var skills by mutableStateOf<List<Skill>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var query by mutableStateOf("")
    var selected by mutableStateOf<Skill?>(null)

    val seances = store.flow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun handleAuth(data: Intent?) {
        if (data == null) { authMessage = "Connexion annulée"; return }
        auth.handleResult(data) { ok, msg ->
            loggedIn = ok
            authMessage = if (ok) null else (msg ?: "Échec de la connexion")
            if (ok) loadSkills()
        }
    }

    fun loadSkills() {
        viewModelScope.launch {
            loading = true; error = null
            try {
                val el = withContext(Dispatchers.IO) { api.get(Config.GATEWAY_URL + Config.SKILLS_PATH) }
                skills = ApiFactory.parseSkills(el)
            } catch (e: Exception) {
                error = "Impossible de charger le catalogue (${e.message}). Vérifiez la Gateway (${Config.GATEWAY_URL}) et Config.SKILLS_PATH."
            } finally { loading = false }
        }
    }

    fun filteredSkills(): List<Skill> {
        val q = query.trim().lowercase()
        return if (q.isEmpty()) skills else skills.filter {
            it.displayTitle().lowercase().contains(q) ||
                (it.description ?: "").lowercase().contains(q) ||
                (it.categoryName() ?: "").lowercase().contains(q)
        }
    }

    /** Retourne un message d'erreur, ou null si la séance est créée. */
    fun addSeance(skill: String, partner: String, date: String, hours: Int, notes: String): String? {
        if (skill.isBlank() || date.isBlank()) return "Compétence et date obligatoires"
        if (hours !in 1..Config.MAX_SESSION_HOURS) return "Durée : 1 à ${Config.MAX_SESSION_HOURS} h"
        if (Credits.balance(seances.value) < hours) return "Crédits insuffisants"
        update(seances.value + Seance(UUID.randomUUID().toString(), skill, partner.ifBlank { "—" }, date, hours, notes))
        return null
    }

    fun setStatus(id: String, status: String) = update(seances.value.map { if (it.id == id) it.copy(status = status) else it })
    fun rate(id: String, r: Int) = update(seances.value.map { if (it.id == id) it.copy(rating = r) else it })

    private fun update(list: List<Seance>) { viewModelScope.launch { store.save(list) } }

    fun logout() { auth.logout(); loggedIn = false; skills = emptyList() }
}
