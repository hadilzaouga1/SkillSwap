package com.skillswap.mobile.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skillswap.mobile.vm.PublicationViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicationScreen(vm: PublicationViewModel, onRetour: () -> Unit, onPublie: () -> Unit) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    val enregistrement by vm.enregistrement.collectAsStateWithLifecycle()
    val erreur by vm.erreur.collectAsStateWithLifecycle()

    var titre by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var niveau by remember { mutableStateOf("DEBUTANT") }
    var categorieId by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Publier une compétence") },
                navigationIcon = {
                    IconButton(onClick = onRetour) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ✅ MessageErreur est importé depuis le même package (Common.kt)
            MessageErreur(erreur)

            OutlinedTextField(titre, { titre = it }, label = { Text("Titre *") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(description, { description = it }, label = { Text("Description") }, minLines = 3, modifier = Modifier.fillMaxWidth())

            Text("Niveau", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("DEBUTANT", "INTERMEDIAIRE", "AVANCE").forEach { n ->
                    FilterChip(selected = niveau == n, onClick = { niveau = n }, label = { Text(n) })
                }
            }

            Text("Catégorie", style = MaterialTheme.typography.labelMedium)
            var expanded by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(categories.find { it.id == categorieId }?.nom ?: "Choisir une catégorie")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    categories.forEach { c ->
                        DropdownMenuItem(text = { Text(c.nom) }, onClick = { categorieId = c.id; expanded = false })
                    }
                }
            }

            Button(
                enabled = titre.isNotBlank() && categorieId != null && !enregistrement,
                onClick = { vm.publier(titre, description, niveau, categorieId!!, onPublie) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (enregistrement) "Publication..." else "Publier") }
        }
    }
}