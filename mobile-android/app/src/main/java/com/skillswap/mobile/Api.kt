package com.skillswap.mobile

import com.google.gson.Gson
import com.google.gson.JsonElement
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Url

interface SkillSwapApi {
    @GET suspend fun get(@Url url: String): JsonElement
}

/** Modèle tolérant : accepte les noms français ou anglais renvoyés par le skill-service. */
class Skill(
    val id: Long?, val titre: String?, val nom: String?, val title: String?,
    val description: String?, val niveau: String?, val level: String?,
    val categorie: JsonElement?, val category: JsonElement?,
    val proprietaire: JsonElement?, val utilisateur: JsonElement?, val statut: String?
) {
    fun displayTitle() = titre ?: nom ?: title ?: "Compétence"
    fun displayLevel() = niveau ?: level ?: "—"
    fun categoryName() = nameOf(categorie ?: category)
    fun ownerName() = nameOf(proprietaire ?: utilisateur)

    private fun nameOf(e: JsonElement?): String? {
        if (e == null || e.isJsonNull) return null
        if (e.isJsonPrimitive) return e.asString
        if (e.isJsonObject) {
            val o = e.asJsonObject
            val full = listOfNotNull(o.get("prenom"), o.get("nom")).filter { !it.isJsonNull }.joinToString(" ") { it.asString }
            if (full.isNotBlank()) return full
            for (k in listOf("name", "username", "email", "libelle")) o.get(k)?.takeIf { !it.isJsonNull }?.let { return it.asString }
        }
        return null
    }
}

object ApiFactory {
    private val gson = Gson()

    fun create(auth: AuthManager): SkillSwapApi {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val b = chain.request().newBuilder()
                auth.freshAccessToken()?.let { b.header("Authorization", "Bearer $it") }
                chain.proceed(b.build())
            }
            .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            .build()
        return Retrofit.Builder()
            .baseUrl(Config.GATEWAY_URL + "/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build().create(SkillSwapApi::class.java)
    }

    /** Accepte [..] ou une page Spring {"content":[..]} */
    fun parseSkills(el: JsonElement): List<Skill> {
        val arr = when {
            el.isJsonArray -> el.asJsonArray
            el.isJsonObject && el.asJsonObject.has("content") -> el.asJsonObject.getAsJsonArray("content")
            else -> return emptyList()
        }
        return arr.map { gson.fromJson(it, Skill::class.java) }
    }
}
