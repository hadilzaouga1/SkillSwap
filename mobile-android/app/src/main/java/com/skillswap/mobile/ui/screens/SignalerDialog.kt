package com.skillswap.mobile.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skillswap.mobile.data.MOTIFS_LITIGE
import com.skillswap.mobile.data.MOTIFS_SIGNALEMENT
import com.skillswap.mobile.data.Repository
import com.skillswap.mobile.ui.vmDe
import com.skillswap.mobile.vm.SignalerViewModel

/** Fenêtre de signalement (US19) ; avec la cible ECHANGE elle ouvre un litige (US22). */
@Composable
fun SignalerDialog(repo: Repository, cible: String, cibleId: Long, onFermer: () -> Unit) {
    val vm = vmDe { SignalerViewModel(repo.api) }
    val etat by vm.etat.collectAsStateWithLifecycle()
    val motifs = if (cible == "ECHANGE") MOTIFS_LITIGE else MOTIFS_SIGNALEMENT
    var motif by remember { mutableStateOf(motifs.first().first) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { vm.reinitialiser(); onFermer() },
        title = { Text(if (cible == "ECHANGE") "Ouvrir un litige" else "Signaler ce contenu") },
        text = {
            if (etat.envoye) Text("Merci, la modération va examiner votre signalement.")
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                motifs.forEach { (code, libelle) ->
                    Row(Modifier.fillMaxWidth()) {
                        RadioButton(selected = motif == code, onClick = { motif = code })
                        Text(libelle, Modifier.padding(top = 12.dp))
                    }
                }
                OutlinedTextField(details, { if (it.length <= 500) details = it }, label = { Text("Détails (facultatif)") }, minLines = 2,
                    modifier = Modifier.fillMaxWidth())
                MessageErreur(etat.erreur)
            }
        },
        confirmButton = {
            if (etat.envoye) TextButton(onClick = { vm.reinitialiser(); onFermer() }) { Text("Fermer") }
            else TextButton(enabled = !etat.enCours, onClick = { vm.envoyer(cible, cibleId, motif, details) }) { Text("Envoyer") }
        },
        dismissButton = { if (!etat.envoye) TextButton(onClick = { vm.reinitialiser(); onFermer() }) { Text("Annuler") } },
    )
}
