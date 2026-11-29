package com.skillswap.mobile

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ds by preferencesDataStore("seances")

/** role: DEMANDEUR | PRESTATAIRE ; status: PLANIFIEE | TERMINEE | ANNULEE */
data class Seance(
    val id: String, val skill: String, val partner: String, val date: String,
    val hours: Int, val notes: String, val role: String = "DEMANDEUR",
    val status: String = "PLANIFIEE", val rating: Int = 0
)

object Credits {
    /** 1h = 1 crédit. Crédits retenus dès la demande, rendus si annulée. */
    fun balance(list: List<Seance>): Int = Config.WELCOME_CREDITS + list.sumOf {
        when {
            it.status == "ANNULEE" -> 0
            it.role == "DEMANDEUR" -> -it.hours
            it.role == "PRESTATAIRE" && it.status == "TERMINEE" -> it.hours
            else -> 0
        }
    }
}

class SeanceStore(ctx: Context) {
    private val ds = ctx.applicationContext.ds
    private val key = stringPreferencesKey("list")
    private val gson = Gson()

    val flow: Flow<List<Seance>> = ds.data.map { p ->
        p[key]?.let { runCatching { gson.fromJson(it, Array<Seance>::class.java).toList() }.getOrNull() } ?: emptyList()
    }

    suspend fun save(list: List<Seance>) { ds.edit { it[key] = gson.toJson(list) } }
}
