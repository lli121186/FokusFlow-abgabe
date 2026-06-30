package com.fokusflow.app.ui.screens

import androidx.compose.runtime.*
import org.koin.androidx.compose.koinViewModel
import com.fokusflow.app.ui.viewmodels.AuthViewModel

@Composable
fun AuthScreen(viewModel: AuthViewModel = koinViewModel()) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    var showMainScreen by remember { mutableStateOf(false) }

    // Check authentication status on first load
    LaunchedEffect(Unit) {
        viewModel.checkAuthStatus()
    }

    when {
        isLoggedIn || showMainScreen -> {
            MainScreen()
        }
        else -> {
            LoginScreen(onLoginSuccess = { showMainScreen = true })
        }
    }
}
