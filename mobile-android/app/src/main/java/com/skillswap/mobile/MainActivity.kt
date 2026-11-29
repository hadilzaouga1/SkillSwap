package com.skillswap.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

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
    val start = if (vm.loggedIn) "home" else "login"
    LaunchedEffect(vm.loggedIn) {
        val route = nav.currentDestination?.route
        if (vm.loggedIn) {
            vm.loadSkills()
            if (route == "login") nav.navigate("home") { popUpTo("login") { inclusive = true } }
        } else if (route != null && route != "login") {
            nav.navigate("login") { popUpTo(0) }
        }
    }
    NavHost(nav, startDestination = start) {
        composable("login") { LoginScreen(vm) }
        composable("home") { HomeScreen(vm, onDetail = { nav.navigate("detail") }) }
        composable("detail") { DetailScreen(vm, onBack = { nav.popBackStack() }, onRequest = { nav.navigate("form") }) }
        composable("form") { SeanceFormScreen(vm, onBack = { nav.popBackStack() }, onDone = { nav.popBackStack("home", false) }) }
    }
}
