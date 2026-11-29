package com.skillswap.mobile.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skillswap.mobile.data.Signalement
import com.skillswap.mobile.vm.ModerationViewModel

private fun libelleCible(type: String) = when (type) {
    "COMPETENCE" -> "Compétence"; "UTILISATEUR" -> "Étudiant"; "AVIS" -> "Avis"; "ECHANGE" -> "Litige d'échange"; else -> type
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModerationScreen(vm: ModerationViewModel, onRetour: () -> Unit) {
    val etat by vm.etat.collectAsStateWithLifecycle()
    var onglet by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(topBar = {
        Column {
            TopAppBar(title = { Text("Modération") },
                navigationIcon = { IconButton(onClick = onRetour) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") } },
                actions = { TextButton(onClick = vm::charger) { Text("Actualiser") } })
            TabRow(selectedTabIndex = onglet) {
                Tab(selected = onglet == 0, onClick = { onglet = 0 }, text = { Text("Compétences (${etat.aValider.size})") })
                Tab(selected = onglet == 1, onClick = { onglet = 1 }, text = { Text("Signalements (${etat.signalements.size})") })
            }
        }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)) {
            item {
                if (etat.enChargement) LinearProgressIndicator(Modifier.fillMaxWidth())
                MessageErreur(etat.erreur)
                etat.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                val vide = if (onglet == 0) etat.aValider.isEmpty() else etat.signalements.isEmpty()
                if (!etat.enChargement && vide && etat.erreur == null)
                    Text(if (onglet == 0) "Rien à valider pour le moment." else "Aucun signalement ouvert.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onglet == 0) items(etat.aValider, key = { "c${it.id}" }) { c ->
                Carte {
                    Text(c.titre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${libelleNiveau(c.niveau)} · ${c.categorie?.nom.orEmpty()}", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (c.description.isNotBlank()) Text(c.description)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.valider(c) }, modifier = Modifier.weight(1f)) { Text("Valider") }
                        OutlinedButton(onClick = { vm.refuser(c) }, modifier = Modifier.weight(1f)) { Text("Refuser") }
                    }
                }
            } else items(etat.signalements, key = { "s${it.id}" }) { s ->
                CarteSignalement(s, etat.analyses[s.id], vm)
            }
        }
    }
}

@Composable
private fun CarteSignalement(s: Signalement, analyse: com.skillswap.mobile.data.AnalyseSignalement?, vm: ModerationViewModel) {
    var note by rememberSaveable(s.id) { mutableStateOf("") }
    Carte {
        Text("${libelleCible(s.targetType)} n° ${s.targetId}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Motif : ${s.reason} · signalé par l'étudiant n° ${s.reporterId}", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(s.details ?: "Aucun détail fourni.")
        analyse?.let {
            Carte {
                Text("Pré-analyse IA : priorité ${it.priority}", fontWeight = FontWeight.Bold)
                Text(it.summary)
                Text("Action conseillée : ${it.suggestedAction}", style = MaterialTheme.typography.bodySmall)
                Text(it.disclaimer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        OutlinedTextField(note, { if (it.length <= 500) note = it }, label = { Text("Note de décision (obligatoire)") }, minLines = 2,
            modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = { vm.analyser(s) }, modifier = Modifier.fillMaxWidth()) { Text("Analyser avec l'IA") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.traiter(s, "ACTION", note) }, modifier = Modifier.weight(1f)) { Text("Donner suite") }
            OutlinedButton(onClick = { vm.traiter(s, "REJETE", note) }, modifier = Modifier.weight(1f)) { Text("Rejeter") }
        }
    }
}
