package com.skillswap.mobile.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.skillswap.mobile.data.Exchange
import com.skillswap.mobile.data.Repository
import com.skillswap.mobile.data.messageUtilisateur
import com.skillswap.mobile.ui.screens.*
import com.skillswap.mobile.vm.CreditsViewModel
import com.skillswap.mobile.vm.MesCompetencesViewModel
import com.skillswap.mobile.vm.ModerationViewModel
import com.skillswap.mobile.vm.PublicationViewModel // ✅ IMPORT AJOUTÉ ICI
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Écrans de l'application une fois l'étudiant connecté (la connexion elle-même est gérée par AuthManager).
 * Routes : home, skill/{id}, seance/{id}, avis/{id}/{titre}, assistant, credits, mescompetences, moderation, publication.
 */
fun NavGraphBuilder.ecransSkillSwap(nav: NavHostController, repo: Repository, deconnexion: () -> Unit) {
    val retour: () -> Unit = { nav.popBackStack() }
    val idArg = listOf(navArgument("id") { type = NavType.LongType })

    composable("home") { Accueil(nav, repo, deconnexion) }

    composable("skill/{id}", arguments = idArg) { e ->
        val ctx = LocalContext.current
        SkillDetailScreen(repo, e.arguments!!.getLong("id"), onRetour = retour, onEnvoye = {
            Toast.makeText(ctx, "Demande envoyée !", Toast.LENGTH_SHORT).show()
            nav.popBackStack()
        })
    }
    composable("seance/{id}", arguments = idArg) { e -> SeanceScreen(repo, e.arguments!!.getLong("id"), retour) }
    composable("avis/{id}/{titre}", arguments = idArg + navArgument("titre") { type = NavType.StringType }) { e ->
        AvisScreen(repo, e.arguments!!.getLong("id"), Uri.decode(e.arguments!!.getString("titre").orEmpty()),
            onRetour = retour, onPublie = retour)
    }
    composable("assistant") {
        AssistantScreen(repo, "accueil", null, onRetour = retour, onCompetence = { id -> nav.navigate("skill/$id") })
    }
    composable("credits") { CreditsScreen(vmDe { CreditsViewModel(repo.api) }, retour) }
    composable("mescompetences") { MesCompetencesScreen(vmDe { MesCompetencesViewModel(repo.api) }, retour) }
    composable("moderation") { ModerationScreen(vmDe { ModerationViewModel(repo.api) }, retour) }

    composable("publication") {
        PublicationScreen(vmDe { PublicationViewModel(repo) }, onRetour = retour, onPublie = { nav.popBackStack() })
    }

}

@Composable
private fun Accueil(nav: NavHostController, repo: Repository, deconnexion: () -> Unit) {
    val ctx = LocalContext.current
    var pret by remember { mutableStateOf(repo.utilisateur != null) }
    var erreur by remember { mutableStateOf<String?>(null) }
    var essai by remember { mutableIntStateOf(0) }
    var refresh by rememberSaveable { mutableIntStateOf(0) }

    // Profil de l'étudiant (créé au premier appel côté identity-service) : nécessaire avant d'afficher les écrans
    LaunchedEffect(essai) {
        try { repo.chargerUtilisateur(); pret = true; erreur = null }
        catch (e: Exception) { erreur = e.messageUtilisateur() }
    }
    // Au retour d'un écran enfant, les listes se rafraîchissent
    val entree by nav.currentBackStackEntryAsState()
    LaunchedEffect(entree?.destination?.route) { if (entree?.destination?.route == "home") refresh++ }

    if (!pret) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (erreur == null) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp)); Text("Chargement de votre profil…")
            } else {
                Text(erreur!!, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { erreur = null; essai++ }) { Text("Réessayer") }
                TextButton(onClick = deconnexion) { Text("Se déconnecter") }
            }
        }
        return
    }

    val actions = HomeActions(
        ouvrirCompetence = { id -> nav.navigate("skill/$id") },
        ouvrirSeance = { id -> nav.navigate("seance/$id") },
        donnerAvis = { e -> nav.navigate("avis/${e.id}/${Uri.encode(e.skillTitle ?: "")}") },
        ajouterAuCalendrier = { e -> ctx.ajouterAuCalendrier(e) },
        ouvrirAssistant = { nav.navigate("assistant") },
        ouvrirLien = { url -> ctx.ouvrirLien(url) },
        ouvrirCredits = { nav.navigate("credits") },
        ouvrirMesCompetences = { nav.navigate("mescompetences") },
        ouvrirModeration = { nav.navigate("moderation") },
        ouvrirPublication = { nav.navigate("publication") }, // ✅ ACTION AJOUTÉE
        deconnexion = deconnexion,
    )
    HomeScreen(repo, actions, refresh)
}

/** Intent implicite : crée un événement dans l'application Calendrier du téléphone. */
private fun Context.ajouterAuCalendrier(e: Exchange) {
    try {
        val debut = LocalDateTime.parse(e.proposedDateTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        startActivity(Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, "SkillSwap : ${e.skillTitle}")
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, debut)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, debut + e.durationHours * 3_600_000L)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "Aucune application Calendrier trouvée.", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(this, "Date de séance invalide.", Toast.LENGTH_SHORT).show()
    }
}