package com.skillswap.mobile

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skillswap.mobile.data.Exchange
import com.skillswap.mobile.data.ProposeTimeRequest
import com.skillswap.mobile.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class AppViewModel(app: Application) : AndroidViewModel(app) {

    // =================================================
    // BASE
    // =================================================

    val auth = AuthManager(app)
    private val api = ApiFactory.create(auth)
    private val store = SeanceStore(app)

    private val repository = Repository(
        app,
        { auth.freshAccessToken() },
        { auth.roles().toSet() }
    )

    // =================================================
    // ECHANGES
    // =================================================

    var recues by mutableStateOf<List<Exchange>>(emptyList())
        private set

    var envoyees by mutableStateOf<List<Exchange>>(emptyList())
        private set

    var echangesLoading by mutableStateOf(false)
        private set

    var echangesError by mutableStateOf<String?>(null)
        private set

    var echangesOffline by mutableStateOf(false)
        private set

    var currentExchange by mutableStateOf<Exchange?>(null)

    // =================================================
    // AUTHENTIFICATION
    // =================================================

    var loggedIn by mutableStateOf(auth.isAuthorized)
        private set

    var authMessage by mutableStateOf<String?>(null)

    // =================================================
    // CATALOGUE
    // =================================================

    var skills by mutableStateOf<List<Skill>>(emptyList())
        private set

    var loading by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    var query by mutableStateOf("")

    var selected by mutableStateOf<Skill?>(null)

    // =================================================
    // SEANCES LOCALES
    // =================================================

    val seances = store.flow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList()
    )

    // =================================================
    // AJOUTS POUR LA FICHE DE SEANCE
    // =================================================

    var note by mutableStateOf("")

    var aiPrep by mutableStateOf<String?>(null)

    /*
     * Ces données restent null tant qu'une fiche distante
     * n'est pas intégrée avec son endpoint.
     */
    var fiche by mutableStateOf<Any?>(null)

    // =================================================
    // AUTH
    // =================================================

    fun handleAuth(data: Intent?) {

        if (data == null) {
            authMessage = "Connexion annulée"
            return
        }

        auth.handleResult(data) { ok, msg ->

            loggedIn = ok

            authMessage = if (ok) {
                null
            } else {
                msg ?: "Échec de la connexion"
            }

            if (ok) {
                loadSkills()
                loadEchanges()
            }
        }
    }

    // =================================================
    // CATALOGUE
    // =================================================

    fun loadSkills() {

        viewModelScope.launch {

            loading = true
            error = null

            try {

                val el = withContext(Dispatchers.IO) {
                    api.get(
                        Config.GATEWAY_URL +
                                Config.SKILLS_PATH
                    )
                }

                skills = ApiFactory.parseSkills(el)

            } catch (e: Exception) {

                error =
                    "Impossible de charger le catalogue (${e.message}). " +
                            "Vérifiez la Gateway (${Config.GATEWAY_URL}) " +
                            "et Config.SKILLS_PATH."

            } finally {

                loading = false
            }
        }
    }

    fun filteredSkills(): List<Skill> {

        val q = query.trim().lowercase()

        return if (q.isEmpty()) {

            skills

        } else {

            skills.filter {

                it.displayTitle().lowercase().contains(q) ||
                        (it.description ?: "")
                            .lowercase()
                            .contains(q) ||
                        (it.categoryName() ?: "")
                            .lowercase()
                            .contains(q)
            }
        }
    }

    // =================================================
    // CREATION SEANCE
    // =================================================

    /**
     * Retourne un message d'erreur, ou null si la séance
     * est créée.
     */

    fun addSeance(
        skill: String,
        partner: String,
        date: String,
        hours: Int,
        notes: String
    ): String? {

        if (skill.isBlank() || date.isBlank()) {
            return "Compétence et date obligatoires"
        }

        if (hours !in 1..Config.MAX_SESSION_HOURS) {
            return "Durée : 1 à ${Config.MAX_SESSION_HOURS} h"
        }

        if (Credits.balance(seances.value) < hours) {
            return "Crédits insuffisants"
        }

        update(
            seances.value + Seance(
                UUID.randomUUID().toString(),
                skill,
                partner.ifBlank { "—" },
                date,
                hours,
                notes
            )
        )

        return null
    }

    fun setStatus(
        id: String,
        status: String
    ) = update(
        seances.value.map {
            if (it.id == id) it.copy(status = status)
            else it
        }
    )

    fun rate(
        id: String,
        r: Int
    ) = update(
        seances.value.map {
            if (it.id == id) it.copy(rating = r)
            else it
        }
    )

    private fun update(
        list: List<Seance>
    ) {

        viewModelScope.launch {
            store.save(list)
        }
    }

    // =================================================
    // DECONNEXION
    // =================================================

    fun logout() {

        auth.logout()

        loggedIn = false
        skills = emptyList()
        recues = emptyList()
        envoyees = emptyList()
        currentExchange = null
    }

    // =================================================
    // CHARGEMENT DES ECHANGES
    // =================================================

    fun loadEchanges() {

        viewModelScope.launch {

            echangesLoading = true
            echangesError = null

            try {

                val received = withContext(Dispatchers.IO) {
                    repository.api.recues()
                }

                val sent = withContext(Dispatchers.IO) {
                    repository.api.envoyees()
                }

                recues = received
                envoyees = sent

                echangesOffline = false

            } catch (e: Exception) {

                echangesOffline = true

                echangesError =
                    e.message ?: "Impossible de charger les échanges."

            } finally {

                echangesLoading = false
            }
        }
    }

    // =================================================
    // ACTIONS ECHANGES
    // =================================================

    fun accepter(id: Long) = actionEchange {
        repository.api.accepter(id)
    }

    fun refuser(id: Long) = actionEchange {
        repository.api.refuser(id)
    }

    fun annuler(id: Long) = actionEchange {
        repository.api.annuler(id)
    }

    fun accepterCreneau(id: Long) = actionEchange {
        repository.api.accepterCreneau(id)
    }

    fun confirmer(id: Long) = actionEchange {
        repository.api.confirmer(id)
    }

    // =================================================
    // PROPOSITION DE CRENEAU
    // =================================================

    fun proposerCreneau(
        id: Long,
        date: String
    ): String? {

        if (date.isBlank()) {
            return "Veuillez saisir une date."
        }

        viewModelScope.launch {

            try {

                repository.api.proposerCreneau(
                    id,
                    ProposeTimeRequest(date)
                )

                loadEchanges()

            } catch (e: Exception) {

                echangesError =
                    e.message ?: "Erreur lors de la proposition."
            }
        }

        return null
    }

    // =================================================
    // EXECUTION DES ACTIONS
    // =================================================

    private fun actionEchange(
        action: suspend () -> Exchange
    ) {

        viewModelScope.launch {

            try {

                action()
                loadEchanges()

            } catch (e: Exception) {

                echangesError =
                    e.message ?: "Erreur lors de l'action."
            }
        }
    }

    // =================================================
    // FICHE DE SEANCE
    // =================================================

    fun openFiche(e: Exchange) {

        currentExchange = e
        note = ""
        fiche = null
        aiPrep = null
    }

    fun saveNote(value: String) {
        note = value
    }

    // =================================================
    // OUVERTURE DOCUMENT
    // =================================================

    fun openFile(
        ctx: android.content.Context,
        url: String,
        fileName: String
    ) {

        try {

            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(url)
            )

            intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
            )

            ctx.startActivity(intent)

        } catch (e: Exception) {

            Toast.makeText(
                ctx,
                "Impossible d'ouvrir le document.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // =================================================
    // PREPARATION IA
    // =================================================

    fun prepareWithAi(e: Exchange) {

        aiPrep = """
            Préparation de séance :

            Compétence : ${e.skillTitle}

            Durée : ${e.hours} heure(s)

            Date : ${e.scheduledAt ?: "Non définie"}

            Préparez :
            - Les objectifs de la séance.
            - Les questions à poser.
            - Les exercices à pratiquer.
            - Les points à réviser.
        """.trimIndent()
    }

    // =================================================
    // AVIS
    // =================================================

    fun leaveReview(
        id: Long,
        rating: Int,
        comment: String,
        onBack: () -> Unit
    ) {

        /*
         * Intégration provisoire :
         * l'envoi réel doit être relié à l'endpoint
         * de review de ton API.
         */

        toast(
            "L'envoi des avis doit être relié à l'API."
        )
    }

    // =================================================
    // MESSAGE
    // =================================================

    fun toast(message: String) {

        Toast.makeText(
            getApplication(),
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}