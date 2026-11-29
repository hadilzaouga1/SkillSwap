package com.skillswap.mobile

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import net.openid.appauth.*
import net.openid.appauth.connectivity.ConnectionBuilder
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Connexion / inscription / mot de passe oublié via les pages Keycloak (OAuth2 + PKCE). */
class AuthManager(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("auth", Context.MODE_PRIVATE)

    // Autorise http:// (Keycloak local en dev)
    private val httpBuilder = ConnectionBuilder { uri: Uri ->
        (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000; readTimeout = 15000; instanceFollowRedirects = false
        }
    }
    private val service = AuthorizationService(
        ctx,
        AppAuthConfiguration.Builder().setConnectionBuilder(httpBuilder).setSkipIssuerHttpsCheck(true).build()
    )

    private var state: AuthState = prefs.getString("state", null)
        ?.let { runCatching { AuthState.jsonDeserialize(it) }.getOrNull() } ?: AuthState()

    val isAuthorized: Boolean get() = state.isAuthorized

    private fun save() = prefs.edit().putString("state", state.jsonSerializeString()).apply()

    private val base get() = "${Config.KEYCLOAK_URL}/realms/${Config.REALM}/protocol/openid-connect"

    /** register=true -> page d'inscription ; resetPassword=true -> page mot de passe oublié ;
     *  sinon page de connexion classique. */
    fun authIntent(register: Boolean, resetPassword: Boolean = false): Intent {
        // ✅ On choisit le bon endpoint selon le cas, sans toucher au login/register existant
        val endpoint = when {
            register -> "$base/registrations"
            resetPassword -> "$base/forgot-credentials"
            else -> "$base/auth"
        }

        val cfg = AuthorizationServiceConfiguration(
            Uri.parse(endpoint),
            Uri.parse("$base/token")
        )

        val req = AuthorizationRequest.Builder(
            cfg, Config.CLIENT_ID, ResponseTypeValues.CODE, Uri.parse(Config.REDIRECT_URI)
        ).setScope("openid profile email").build()

        return service.getAuthorizationRequestIntent(req)
    }

    fun handleResult(data: Intent, done: (Boolean, String?) -> Unit) {
        val resp = AuthorizationResponse.fromIntent(data)
        val ex = AuthorizationException.fromIntent(data)
        if (resp == null) { done(false, ex?.errorDescription ?: ex?.error ?: "Connexion annulée"); return }
        state.update(resp, ex)
        service.performTokenRequest(resp.createTokenExchangeRequest()) { tr, e ->
            state.update(tr, e); save()
            done(tr != null && e == null, e?.errorDescription ?: e?.error)
        }
    }

    /** Token valide (rafraîchi si besoin). Appelé depuis un thread réseau OkHttp. */
    fun freshAccessToken(): String? {
        if (!state.isAuthorized) return null
        val latch = CountDownLatch(1)
        var token: String? = null
        state.performActionWithFreshTokens(service) { access, _, _ -> token = access; latch.countDown() }
        latch.await(15, TimeUnit.SECONDS)
        save()
        return token
    }

    fun claims(): JSONObject? = runCatching {
        val t = state.accessToken ?: state.idToken ?: return null
        val payload = t.split(".")[1]
        JSONObject(String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)))
    }.getOrNull()

    fun roles(): List<String> {
        val arr = claims()?.optJSONObject("realm_access")?.optJSONArray("roles") ?: return emptyList()
        return (0 until arr.length()).map { arr.getString(it) }
            .filter { it in setOf("STUDENT", "MODERATOR", "ADMIN") }
    }

    fun logout() {
        val idToken = state.idToken
        state = AuthState(); save()
        Thread {
            runCatching {
                val u = "$base/logout?client_id=${Config.CLIENT_ID}" + (idToken?.let { "&id_token_hint=$it" } ?: "")
                (URL(u).openConnection() as HttpURLConnection).apply { connectTimeout = 5000 }.responseCode
            }
        }.start()
    }
}