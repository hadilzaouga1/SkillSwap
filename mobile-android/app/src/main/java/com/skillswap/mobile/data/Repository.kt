package com.skillswap.mobile.data

import android.content.Context
import com.skillswap.mobile.Config
import com.skillswap.mobile.data.local.AppDatabase
import com.skillswap.mobile.data.local.CacheStore
import com.skillswap.mobile.data.local.RoomCacheStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.io.IOException


/**
 * Accès aux données du backend (via la passerelle) pour toutes les fonctions hors authentification.
 *
 * L'authentification reste entièrement gérée par AuthManager (AppAuth / Keycloak) : ce dépôt ne fait que lui
 * demander un jeton valide ([jeton]) et lire les rôles du jeton ([roles]).
 */
class Repository(
    private val context: Context,
    private val jeton: () -> String?,
    private val roles: () -> Set<String>,
) {
    @Volatile var utilisateur: Utilisateur? = null
        private set

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    private val http = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val b = chain.request().newBuilder()
            jeton()?.let { b.header("Authorization", "Bearer $it") }
            chain.proceed(b.build())
        }
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
        .build()

    val api: Api = Retrofit.Builder()
        .baseUrl(Config.GATEWAY_URL.trimEnd('/') + "/api/")
        .client(http)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(Api::class.java)

    private val database: AppDatabase by lazy { AppDatabase.creer(context) }

    /** Cache local Room (catalogue et échanges) pour le mode hors ligne. */
    val cache: CacheStore by lazy { RoomCacheStore(database.cacheDao()) }

    private val prefs by lazy { context.getSharedPreferences("donnees", Context.MODE_PRIVATE) }

    /** Adresse du serveur sans le suffixe /api/ (pour ouvrir les PDF de compétences). */
    fun urlAbsolue(chemin: String): String =
        if (chemin.startsWith("http")) chemin else Config.GATEWAY_URL.trimEnd('/') + chemin

    /**
     * Charge le profil de l'étudiant connecté (créé au premier appel par l'identity-service) et son rôle.
     * Si un autre étudiant s'est connecté depuis, le cache local de l'ancien est effacé.
     */
    suspend fun chargerUtilisateur(): Utilisateur {
        val p = api.monProfil()
        val u = Utilisateur(p.id, p.nom, p.email, roleApplicatif(roles()))
        val precedent = prefs.getLong("dernier_utilisateur", -1L)
        if (precedent != -1L && precedent != u.id) withContext(Dispatchers.IO) { database.clearAllTables() }
        prefs.edit().putLong("dernier_utilisateur", u.id).apply()
        utilisateur = u
        return u
    }

    /** À la déconnexion : les données du cache appartiennent à l'ancien utilisateur. */
    suspend fun deconnexion() {
        utilisateur = null
        prefs.edit().remove("dernier_utilisateur").apply()
        withContext(Dispatchers.IO) { database.clearAllTables() }
    }

    suspend fun telechargerPdf(exchangeId: Long, support: Support): File {
        val dossier = File(context.cacheDir, "pdf").apply { mkdirs() }
        val fichier = File(dossier, "seance-$exchangeId-${support.id}.pdf")
        api.telechargerPdf(exchangeId, support.id).use { corps ->
            corps.byteStream().use { entree -> fichier.outputStream().use { entree.copyTo(it) } }
        }
        return fichier
    }

    suspend fun envoyerPdf(exchangeId: Long, octets: ByteArray, nomFichier: String, titre: String): Support {
        val fichier = MultipartBody.Part.createFormData("file", nomFichier, octets.toRequestBody("application/pdf".toMediaType()))
        val titrePart = MultipartBody.Part.createFormData("title", titre)
        return api.ajouterPdf(exchangeId, fichier, titrePart)
    }

    suspend fun signalerFiche(exchangeId: Long) {
        try { api.syncNotificationFiche(exchangeId) } catch (_: Exception) {}
    }

    suspend fun signaler(exchangeId: Long) {
        try { api.syncNotification(exchangeId) } catch (_: Exception) {}
    }
}

/** Rôle applicatif d'après les rôles Keycloak : ADMIN > MODERATEUR > ETUDIANT (noms français ou anglais acceptés). */
fun roleApplicatif(roles: Set<String>): String = when {
    "ADMIN" in roles -> "ADMIN"
    "MODERATEUR" in roles || "MODERATOR" in roles -> "MODERATEUR"
    else -> "ETUDIANT"
}

/** Message lisible pour une réponse d'erreur HTTP du backend. */
fun messageDepuisReponse(code: Int, corps: String): String {
    return Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(corps)?.groupValues?.get(1)
        ?: when (code) {
            401 -> "Session expirée : reconnectez-vous."
            403 -> "Action non autorisée."
            else -> "Erreur du serveur ($code)."
        }
}

fun Throwable.messageUtilisateur(): String = when (this) {
    is HttpException -> messageDepuisReponse(code(), response()?.errorBody()?.string().orEmpty())
    is IOException -> "Impossible de joindre le serveur. Vérifiez que le backend est démarré et que « adb reverse » est lancé (ports 8085 et 8180)."
    else -> message ?: "Erreur inconnue."
}
