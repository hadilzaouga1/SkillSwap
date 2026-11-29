package com.skillswap.mobile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------- Login / Inscription / Mot de passe oublié
@Composable
fun LoginScreen(vm: AppViewModel) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.handleAuth(it.data) }
    Column(
        Modifier.fillMaxSize().padding(28.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("SkillSwap", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("1 heure de service = 1 crédit", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(36.dp))
        Button({ launcher.launch(vm.auth.authIntent(false)) }, Modifier.fillMaxWidth()) { Text("Se connecter") }
        Spacer(Modifier.height(12.dp))
        OutlinedButton({ launcher.launch(vm.auth.authIntent(true)) }, Modifier.fillMaxWidth()) { Text("Créer un compte") }
        Spacer(Modifier.height(4.dp))
        TextButton({ launcher.launch(vm.auth.authIntent(false, resetPassword = true)) }) { Text("Mot de passe oublié ?") }
        vm.authMessage?.let { Spacer(Modifier.height(16.dp)); Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

// ---------------------------------------------------------------- Accueil avec onglets
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel, onDetail: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val titles = listOf("Catalogue", "Séances", "Solde", "Profil")
    Scaffold(
        topBar = { TopAppBar(title = { Text(titles[tab]) }) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.Home, null) }, label = { Text("Catalogue") })
                NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.AutoMirrored.Filled.List, null) }, label = { Text("Séances") })
                NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Default.Star, null) }, label = { Text("Solde") })
                NavigationBarItem(tab == 3, { tab = 3 }, { Icon(Icons.Default.Person, null) }, label = { Text("Profil") })
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> CatalogTab(vm, onDetail)
                1 -> SeancesTab(vm)
                2 -> BalanceTab(vm)
                else -> ProfileTab(vm)
            }
        }
    }
}

@Composable
fun CatalogTab(vm: AppViewModel, onDetail: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        OutlinedTextField(
            vm.query, { vm.query = it }, Modifier.fillMaxWidth(),
            label = { Text("Rechercher (titre, catégorie…)") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        if (vm.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        vm.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            TextButton({ vm.loadSkills() }) { Text("Réessayer") }
        }
        val list = vm.filteredSkills()
        if (!vm.loading && vm.error == null && list.isEmpty()) Text("Aucune compétence trouvée.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list) { s ->
                // ⚠️ CORRECTION ICI : onClick nommé, puis modifier nommé
                Card(onClick = { vm.selected = s; onDetail() }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(s.displayTitle(), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        s.categoryName()?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                        Text("Niveau : ${s.displayLevel()}", fontSize = 13.sp)
                        s.description?.let { Text(it, maxLines = 2, fontSize = 13.sp) }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Détail compétence
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(vm: AppViewModel, onBack: () -> Unit, onRequest: () -> Unit) {
    val s = vm.selected
    Scaffold(topBar = {
        TopAppBar(title = { Text("Détail") }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
        })
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (s == null) { Text("Aucune compétence sélectionnée"); return@Column }
            Text(s.displayTitle(), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            s.categoryName()?.let { Text("Catégorie : $it") }
            Text("Niveau : ${s.displayLevel()}")
            s.ownerName()?.let { Text("Proposé par : $it") }
            Text(s.description ?: "Pas de description.")
            Spacer(Modifier.weight(1f))
            Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) { Text("Demander une séance (fiche de séance)") }
        }
    }
}

// ---------------------------------------------------------------- Fiche de séance
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeanceFormScreen(vm: AppViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val s = vm.selected
    var skill by remember { mutableStateOf(s?.displayTitle() ?: "") }
    var partner by remember { mutableStateOf(s?.ownerName() ?: "") }
    var date by remember { mutableStateOf("") }
    var hours by remember { mutableIntStateOf(1) }
    var notes by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val seances by vm.seances.collectAsState()

    Scaffold(topBar = {
        TopAppBar(title = { Text("Fiche de séance") }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
        })
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Solde actuel : ${Credits.balance(seances)} crédit(s)", fontWeight = FontWeight.Bold)
            OutlinedTextField(skill, { skill = it }, Modifier.fillMaxWidth(), label = { Text("Compétence") })
            OutlinedTextField(partner, { partner = it }, Modifier.fillMaxWidth(), label = { Text("Partenaire (prestataire)") })
            OutlinedTextField(date, { date = it }, Modifier.fillMaxWidth(), label = { Text("Date et heure (ex. 05/12/2026 14:00)") })
            Text("Durée (max ${Config.MAX_SESSION_HOURS} h) = $hours crédit(s)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (h in 1..Config.MAX_SESSION_HOURS)
                    FilterChip(hours == h, { hours = h }, { Text("$h h") })
            }
            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Objectifs / notes") }, minLines = 3)
            err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button({
                err = vm.addSeance(skill, partner, date, hours, notes)
                if (err == null) onDone()
            }, Modifier.fillMaxWidth()) { Text("Enregistrer la séance") }
        }
    }
}

// ---------------------------------------------------------------- Mes séances
@Composable
fun SeancesTab(vm: AppViewModel) {
    val list by vm.seances.collectAsState()
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Aucune séance. Choisissez une compétence dans le catalogue.") }
        return
    }
    LazyColumn(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(list, key = { it.id }) { x ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(x.skill, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Avec ${x.partner} — ${x.date} — ${x.hours} h")
                    if (x.notes.isNotBlank()) Text(x.notes, fontSize = 13.sp)
                    AssistChip({}, label = { Text(x.status) })
                    if (x.status == "PLANIFIEE") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ vm.setStatus(x.id, "TERMINEE") }) { Text("Confirmer") }
                        OutlinedButton({ vm.setStatus(x.id, "ANNULEE") }) { Text("Annuler") }
                    }
                    if (x.status == "TERMINEE") {
                        Text(if (x.rating == 0) "Noter le partenaire :" else "Votre note : ${x.rating}/5")
                        if (x.rating == 0) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (n in 1..5) TextButton({ vm.rate(x.id, n) }) { Text("$n★") }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Solde
@Composable
fun BalanceTab(vm: AppViewModel) {
    val list by vm.seances.collectAsState()
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Solde de crédits")
                Text("${Credits.balance(list)}", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
        Text("Historique", fontWeight = FontWeight.Bold)
        Text("+ ${Config.WELCOME_CREDITS} crédits de bienvenue")
        list.forEach {
            val txt = when {
                it.status == "ANNULEE" -> "0 (annulée) — ${it.skill}"
                it.role == "DEMANDEUR" -> "- ${it.hours} (retenu) — ${it.skill}"
                it.status == "TERMINEE" -> "+ ${it.hours} — ${it.skill}"
                else -> "0 — ${it.skill}"
            }
            Text(txt)
        }
    }
}

// ---------------------------------------------------------------- Profil
@Composable
fun ProfileTab(vm: AppViewModel) {
    val c = vm.auth.claims()
    val name = c?.optString("name").takeUnless { it.isNullOrBlank() } ?: c?.optString("preferred_username") ?: "—"
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(name, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("E-mail : ${c?.optString("email").takeUnless { it.isNullOrBlank() } ?: "—"}")
        Text("Rôles : ${vm.auth.roles().joinToString().ifBlank { "—" }}")
        Spacer(Modifier.height(16.dp))
        Button({ vm.logout() }, Modifier.fillMaxWidth()) { Text("Se déconnecter") }
    }
}