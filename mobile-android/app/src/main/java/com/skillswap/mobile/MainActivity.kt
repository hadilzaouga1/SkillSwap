package com.skillswap.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.skillswap.mobile.data.Repository
import com.skillswap.mobile.ui.ecransSkillSwap

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF0F766E), secondary = Color(0xFFF59E0B))) {
                Surface { SkillSwapApp() }
            }
        }
    }
}

@Composable
fun SkillSwapApp(vm: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    val ctx = LocalContext.current

    // Initialisation du Repository avec l'AuthManager
    val repo = remember(vm) {
        Repository(ctx.applicationContext, { vm.auth.freshAccessToken() }, { rolesRealm(vm.auth) })
    }

    val start = if (vm.loggedIn) "home" else "login"

    LaunchedEffect(vm.loggedIn) {
        val route = nav.currentDestination?.route
        if (vm.loggedIn) {
            if (route == "login") nav.navigate("home") { popUpTo("login") { inclusive = true } }
        } else if (route != null && route != "login") {
            nav.navigate("login") { popUpTo(0) }
        }
    }

    NavHost(nav, startDestination = start) {
        composable("login") { LoginScreen(vm) }
        // Tous les écrans avancés gérés par votre Navigation.kt
        ecransSkillSwap(nav, repo, deconnexion = { vm.logout() })
    }
}

/** Rôles Keycloak (realm_access.roles) du jeton courant. */
private fun rolesRealm(auth: AuthManager): Set<String> {
    val arr = auth.claims()?.optJSONObject("realm_access")?.optJSONArray("roles") ?: return emptySet()
    return (0 until arr.length()).map { arr.getString(it) }.toSet()
}