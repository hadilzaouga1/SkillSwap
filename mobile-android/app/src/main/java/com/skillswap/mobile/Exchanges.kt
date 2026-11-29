package com.skillswap.mobile

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.CalendarContract
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.skillswap.mobile.data.Exchange
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExchangesTab(vm: AppViewModel, go: (String) -> Unit) {

    var sub by rememberSaveable { mutableIntStateOf(0) }
    var proposeFor by remember { mutableStateOf<Exchange?>(null) }

    val list = if (sub == 0) vm.recues else vm.envoyees

    Column(Modifier.fillMaxSize()) {

        TabRow(selectedTabIndex = sub) {
            Tab(
                selected = sub == 0,
                onClick = { sub = 0 },
                text = { Text("Reçues (${vm.recues.size})") }
            )

            Tab(
                selected = sub == 1,
                onClick = { sub = 1 },
                text = { Text("Envoyées (${vm.envoyees.size})") }
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {

            OfflineBanner(vm.echangesOffline && list.isNotEmpty())

            if (vm.echangesLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            ErrorBanner(vm.echangesError) {
                vm.loadEchanges()
            }

            if (!vm.echangesLoading &&
                list.isEmpty() &&
                vm.echangesError == null
            ) {
                Text(
                    if (sub == 0)
                        "Aucune demande reçue."
                    else
                        "Aucune demande envoyée."
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                items(list, key = { it.id }) { e ->

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                contentDescription =
                                    "${e.skillTitle}, ${statusLabel(e.status)}"
                            }
                    ) {

                        Column(
                            Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {

                            Text(
                                e.skillTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Text(
                                (
                                        if (sub == 0)
                                            "De : étudiant #${e.requesterId}"
                                        else
                                            "À : étudiant #${e.providerId}"
                                        ) + " — ${e.hours} h",
                                fontSize = 13.sp
                            )

                            Text(
                                "Date : ${dateLisible(e.scheduledAt)}",
                                fontSize = 13.sp
                            )

                            if (e.message.isNotBlank()) {
                                Text(
                                    e.message,
                                    fontSize = 13.sp
                                )
                            }

                            SuggestionChip(
                                onClick = {},
                                label = { Text(statusLabel(e.status)) }
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {

                                val received = sub == 0

                                when (e.status) {

                                    "PENDING" -> {

                                        if (received) {

                                            Button(
                                                onClick = {
                                                    vm.accepter(e.id)
                                                }
                                            ) {
                                                Text("Accepter")
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    vm.refuser(e.id)
                                                }
                                            ) {
                                                Text("Refuser")
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    proposeFor = e
                                                }
                                            ) {
                                                Text("Proposer un créneau")
                                            }

                                        } else {

                                            OutlinedButton(
                                                onClick = {
                                                    vm.annuler(e.id)
                                                }
                                            ) {
                                                Text("Annuler")
                                            }
                                        }
                                    }

                                    "TIME_PROPOSED" -> {

                                        if (!received) {

                                            Button(
                                                onClick = {
                                                    vm.accepterCreneau(e.id)
                                                }
                                            ) {
                                                Text("Accepter le créneau")
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    vm.refuser(e.id)
                                                }
                                            ) {
                                                Text("Refuser")
                                            }
                                        }
                                    }

                                    "ACCEPTED" -> {

                                        if (!received) {

                                            Button(
                                                onClick = {
                                                    vm.confirmer(e.id)
                                                }
                                            ) {
                                                Text("Confirmer la séance")
                                            }
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                vm.openFiche(e)
                                                go("fiche")
                                            }
                                        ) {
                                            Text("Fiche de séance")
                                        }
                                    }

                                    "CONFIRMED", "COMPLETED" -> {

                                        OutlinedButton(
                                            onClick = {
                                                vm.openFiche(e)
                                                go("fiche")
                                            }
                                        ) {
                                            Text("Fiche de séance")
                                        }

                                        if (!received) {

                                            Button(
                                                onClick = {
                                                    vm.currentExchange = e
                                                    go("review")
                                                }
                                            ) {
                                                Text("Laisser un avis")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    proposeFor?.let { e ->

        var date by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = {
                proposeFor = null
            },

            title = {
                Text("Proposer un créneau")
            },

            text = {

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = {
                            Text("Date et heure")
                        },
                        placeholder = {
                            Text("jj/mm/aaaa hh:mm")
                        },
                        singleLine = true
                    )

                    err?.let {

                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }
                }
            },

            confirmButton = {

                TextButton(
                    onClick = {

                        err = vm.proposerCreneau(e.id, date)

                        if (err == null) {
                            proposeFor = null
                        }
                    }
                ) {
                    Text("Envoyer")
                }
            },

            dismissButton = {

                TextButton(
                    onClick = {
                        proposeFor = null
                    }
                ) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
fun FicheScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onReview: () -> Unit
) {

    val e = vm.currentExchange
    val ctx = LocalContext.current

    ScreenScaffold(
        title = "Fiche de séance",
        onBack = onBack
    ) { pad ->

        Column(
            Modifier
                .padding(pad)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            if (e == null) {

                Text("Aucune séance sélectionnée.")
                return@ScreenScaffold
            }

            val link = e.meetingLink ?: "https://meet.jit.si/SkillSwap-${e.id}"

            Card(
                Modifier.fillMaxWidth()
            ) {

                Column(
                    Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        e.skillTitle,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text("Statut : ${statusLabel(e.status)}")

                    Text("Date : ${dateLisible(e.scheduledAt)}")

                    Text(
                        "Durée : ${e.hours} h " +
                                "(${e.hours} crédit${if (e.hours > 1) "s" else ""})"
                    )

                    Text("Demandeur ID : ${e.requesterId}")

                    Text("Prestataire ID : ${e.providerId}")
                    if (e.message.isNotBlank()) {
                        Text("Message : ${e.message}")
                    }
                }
            }

            Text(
                "Visioconférence",
                fontWeight = FontWeight.Bold
            )

            Button(
                onClick = {
                    openUrl(ctx, link)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Rejoindre la visio")
            }

            Text(
                link,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                "Mes notes",
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = vm.note,
                onValueChange = {
                    vm.saveNote(it)
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                label = {
                    Text("Objectifs, points à revoir…")
                }
            )

            Text(
                "Actions",
                fontWeight = FontWeight.Bold
            )

            OutlinedButton(
                onClick = {
                    ctx.startActivity(
                        sharePdf(ctx, e, vm.note, link)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Exporter / partager la fiche en PDF")
            }

            OutlinedButton(
                onClick = {
                    ctx.startActivity(addToCalendar(e))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ajouter au calendrier")
            }

            if (e.status == "CONFIRMED" ||
                e.status == "COMPLETED"
            ) {

                Button(
                    onClick = onReview,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Laisser un avis")
                }
            }
        }
    }
}

private fun addToCalendar(e: Exchange): Intent {

    val start = runCatching {

        SimpleDateFormat(
            "yyyy-MM-dd'T'HH:mm",
            Locale.US
        ).parse(
            (e.scheduledAt ?: "").take(16)
        )?.time

    }.getOrNull()

    return Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(
            CalendarContract.Events.TITLE,
            "SkillSwap : ${e.skillTitle}"
        )
        .putExtra(
            CalendarContract.Events.DESCRIPTION,
            e.message
        )
        .apply {

            if (start != null) {

                putExtra(
                    CalendarContract.EXTRA_EVENT_BEGIN_TIME,
                    start
                )

                putExtra(
                    CalendarContract.EXTRA_EVENT_END_TIME,
                    start + e.hours * 3_600_000L
                )
            }
        }
}
private fun sharePdf(
    ctx: Context,
    e: Exchange,
    note: String,
    link: String
): Intent {

    val doc = PdfDocument()

    val page = doc.startPage(
        PdfDocument.PageInfo.Builder(595, 842, 1).create()
    )

    val canvas = page.canvas

    val title = Paint().apply {
        textSize = 22f
        isFakeBoldText = true
    }

    val txt = Paint().apply {
        textSize = 14f
    }

    var y = 60f

    canvas.drawText(
        "SkillSwap - Fiche de séance",
        40f,
        y,
        title
    )

    y += 40f

    val lines = listOf(
        "Compétence : ${e.skillTitle}",
        "Statut : ${statusLabel(e.status)}",
        "Date : ${dateLisible(e.scheduledAt)}",
        "Durée : ${e.hours} h",
        "Visio : $link",
        "",
        "Message : ${e.message}",
        "",
        "Notes :",
        note
    )

    lines.flatMap { it.chunked(78) }.forEach {

        if (y < 800f) {

            canvas.drawText(
                it,
                40f,
                y,
                txt
            )

            y += 22f
        }
    }

    doc.finishPage(page)

    val f = File(
        File(ctx.cacheDir, "pdf").apply {
            mkdirs()
        },
        "fiche_seance_${e.id}.pdf"
    )

    f.outputStream().use {
        doc.writeTo(it)
    }

    doc.close()

    val uri = FileProvider.getUriForFile(
        ctx,
        "${ctx.packageName}.fileprovider",
        f
    )

    val sendIntent = Intent(Intent.ACTION_SEND)
        .setType("application/pdf")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    return Intent.createChooser(
        sendIntent,
        "Partager la fiche de séance"
    )
}
@Composable
fun ReviewScreen(
    vm: AppViewModel,
    onBack: () -> Unit
) {

    val e = vm.currentExchange

    var rating by remember {
        mutableIntStateOf(0)
    }

    var comment by remember {
        mutableStateOf("")
    }

    ScreenScaffold(
        title = "Laisser un avis",
        onBack = onBack
    ) { pad ->

        Column(
            Modifier
                .padding(pad)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Text(
                e?.skillTitle ?: "—",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Row {

                for (i in 1..5) {

                    IconButton(
                        onClick = {
                            rating = i
                        }
                    ) {

                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "$i étoile(s)",
                            tint = if (i <= rating)
                                Color(0xFFF59E0B)
                            else
                                Color.LightGray
                        )
                    }
                }
            }

            OutlinedTextField(
                value = comment,
                onValueChange = {
                    comment = it
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                label = {
                    Text("Commentaire (facultatif)")
                }
            )

            Button(
                onClick = {

                    if (e != null && rating > 0) {

                        vm.leaveReview(
                            e.id,
                            rating,
                            comment,
                            onBack
                        )

                    } else {

                        vm.toast("Choisissez une note.")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Publier l'avis")
            }
        }
    }
}

@Composable
private fun ScreenScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {

    Scaffold {

            innerPadding ->

        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                TextButton(
                    onClick = onBack
                ) {
                    Text("← Retour")
                }

                Text(
                    title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }

            content(PaddingValues())
        }
    }
}

@Composable
private fun OfflineBanner(
    visible: Boolean
) {

    if (visible) {

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        ) {

            Text(
                "Mode hors ligne : affichage des données disponibles.",
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String?,
    retry: () -> Unit
) {

    if (message != null) {

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            )
        ) {

            Column(
                Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                Text(
                    message,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )

                TextButton(
                    onClick = retry
                ) {
                    Text("Réessayer")
                }
            }
        }
    }
}

private fun statusLabel(
    status: String
): String {

    return when (status) {

        "PENDING" -> "En attente"

        "TIME_PROPOSED" -> "Créneau proposé"

        "ACCEPTED" -> "Acceptée"

        "CONFIRMED" -> "Confirmée"

        "COMPLETED" -> "Terminée"

        "CANCELLED" -> "Annulée"

        "REJECTED" -> "Refusée"

        else -> status
    }
}

private fun dateLisible(date: String?): String {

    if (date.isNullOrBlank()) {
        return "Non définie"
    }

    val formats = listOf(
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm",
        "yyyy-MM-dd HH:mm",
        "dd/MM/yyyy HH:mm"
    )

    for (format in formats) {

        val parser = SimpleDateFormat(
            format,
            Locale.getDefault()
        )

        parser.isLenient = false

        val parsedDate = try {
            parser.parse(date)
        } catch (e: Exception) {
            null
        }

        if (parsedDate != null) {

            val formatter = SimpleDateFormat(
                "dd/MM/yyyy HH:mm",
                Locale.getDefault()
            )

            return formatter.format(parsedDate)
        }
    }

    return date
}

private fun openUrl(
    ctx: Context,
    url: String
) {

    try {

        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(url)
        )

        ctx.startActivity(intent)

    } catch (e: Exception) {

        e.printStackTrace()
    }
}