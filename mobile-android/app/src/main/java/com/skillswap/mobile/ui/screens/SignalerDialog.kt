package com.skillswap.mobile.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skillswap.mobile.data.MOTIFS_SIGNALEMENT
import com.skillswap.mobile.vm.SignalerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignalerDialog(
    vm: SignalerViewModel,
    cible: String,
    idCible: Long,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val etat by vm.etat.collectAsStateWithLifecycle()
    // On sécurise le premier élément au cas où la liste serait vide
    var motif by remember { mutableStateOf(MOTIFS_SIGNALEMENT.firstOrNull()?.first ?: "INAPPROPRIE") }
    var details by remember { mutableStateOf("") }

    LaunchedEffect(etat.envoye) {
        if (etat.envoye) {
            onSuccess()
            vm.reinitialiser()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Signaler ce contenu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Motif du signalement", style = MaterialTheme.typography.labelMedium)
                MOTIFS_SIGNALEMENT.forEach { (code, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = motif == code, onClick = { motif = code })
                        Text(label)
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Détails (optionnel)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                // Assurez-vous que MessageErreur existe dans Common.kt
                MessageErreur(etat.erreur)
            }
        },
        confirmButton = {
            Button(
                enabled = !etat.enCours,
                onClick = { vm.envoyer(cible, idCible, motif, details) }
            ) { Text(if (etat.enCours) "Envoi..." else "Signaler") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}