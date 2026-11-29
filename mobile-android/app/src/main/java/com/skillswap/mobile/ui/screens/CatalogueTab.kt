package com.skillswap.mobile.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skillswap.mobile.data.Competence
import com.skillswap.mobile.data.Repository
import com.skillswap.mobile.ui.vmDe
import com.skillswap.mobile.vm.CatalogueViewModel
import com.skillswap.mobile.vm.NIVEAUX
import com.skillswap.mobile.vm.RecommandationsViewModel

@Composable
fun CatalogueTab(repo: Repository, onCompetence: (Long) -> Unit, refresh: Int) {
    val vm = vmDe { CatalogueViewModel(repo.api, repo.cache) }
    val etat by vm.etat.collectAsStateWithLifecycle()
    val liste by vm.competences.collectAsStateWithLifecycle()
    LaunchedEffect(refresh) { if (refresh > 0) vm.rafraichir() }
    val recoVm = vmDe { RecommandationsViewModel(repo.api) }
    val reco by recoVm.etat.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BlocRecommandations(reco.liste, reco.vide, recoVm::recommander, onCompetence)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(etat.motCle, vm::changerMotCle, singleLine = true, label = { Text("Rechercher une compétence") },
                modifier = Modifier.weight(1f))
            IconButton(onClick = vm::basculerGrille) {
                Icon(if (etat.grille) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                    contentDescription = if (etat.grille) "Afficher en liste" else "Afficher en grille")
            }
        }
        // Filtres : niveau puis catégorie
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(etat.niveau == null, { vm.choisirNiveau(null) }, label = { Text("Tous niveaux") }) }
            items(NIVEAUX, key = { it.first }) { (code, nom) ->
                FilterChip(etat.niveau == code, { vm.choisirNiveau(if (etat.niveau == code) null else code) }, label = { Text(nom) })
            }
        }
        if (etat.categories.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(etat.categorieId == null, { vm.choisirCategorie(null) }, label = { Text("Toutes catégories") }) }
                items(etat.categories, key = { it.id }) { c ->
                    FilterChip(etat.categorieId == c.id, { vm.choisirCategorie(if (etat.categorieId == c.id) null else c.id) }, label = { Text(c.nom) })
                }
            }
        }
        BandeauHorsLigne(etat.horsLigne)
        if (etat.erreur != null && !etat.horsLigne) MessageErreur(etat.erreur)
        if (etat.enChargement) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!etat.enChargement && liste.isEmpty()) Text("Aucune compétence trouvée.", color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (etat.grille) {
            LazyVerticalGrid(GridCells.Adaptive(170.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(liste, key = { it.id }) { c -> CarteCompetence(c, onCompetence) }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(liste, key = { it.id }) { c -> CarteCompetence(c, onCompetence) }
            }
        }
    }
}

@Composable
fun CarteCompetence(c: Competence, onClick: (Long) -> Unit) {
    Carte(Modifier.animateContentSize().clickable { onClick(c.id) }.semantics { contentDescription = "Compétence ${c.titre}" }) {
        Text(c.titre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            c.categorie?.let { Etiquette(it.nom) }
            if (c.niveau.isNotBlank()) Etiquette(libelleNiveau(c.niveau))
        }
        Text(c.description, maxLines = 3, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Voir le détail →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

/** US29 : « Recommandé pour vous » (centres d'intérêt séparés par des virgules). */
@Composable
private fun BlocRecommandations(liste: List<com.skillswap.mobile.data.Recommandation>, vide: Boolean,
                                onRechercher: (String) -> Unit, onCompetence: (Long) -> Unit) {
    var ouvert by rememberSaveable { mutableStateOf(false) }
    var saisie by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onClick = { ouvert = !ouvert }) { Text(if (ouvert) "Masquer les recommandations" else "✨ Recommandé pour vous (${liste.size})") }
        if (ouvert) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(saisie, { saisie = it }, singleLine = true, label = { Text("Vos intérêts : java, guitare") }, modifier = Modifier.weight(1f))
                Button(onClick = { onRechercher(saisie) }) { Text("OK") }
            }
            if (vide) Text("Aucune recommandation : essayez d'autres mots.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            liste.forEach { r ->
                OutlinedCard(onClick = { onCompetence(r.id) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(r.titre, fontWeight = FontWeight.Bold)
                        Text(r.raison, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
