package com.fokusflow.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.fokusflow.app.data.repository.AuthRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import com.fokusflow.app.notifications.NotificationManager

class AuthViewModel : ViewModel(), KoinComponent {
    private val authRepository: AuthRepository by inject()
    private val notificationManager: NotificationManager by inject()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()
    
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    
    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn = _isLoggedIn.asStateFlow()
    
    private val _email = MutableStateFlow("")
    val email = _email.asStateFlow()
    
    private val _password = MutableStateFlow("")
    val password = _password.asStateFlow()
    
    private val _name = MutableStateFlow("")
    val name = _name.asStateFlow()
    
    init {
        // Reagiere auf Änderungen des gespeicherten JWT-Tokens: wenn Token entfernt wird (z. B. nach 401),
        // wird _isLoggedIn automatisch auf false gesetzt und die AuthScreen zeigt wieder das Login.
        viewModelScope.launch {
            authRepository.getJwtToken().collect { token ->
                _isLoggedIn.value = token != null
                // Wenn ein Token vorhanden ist, Notification-Setup initialisieren (FCM-Token registrieren)
                if (token != null) {
                    try {
                        notificationManager.initialize()
                    } catch (_: Exception) { }
                }
            }
        }
    }

    fun updateEmail(email: String) {
        _email.value = email
    }
    
    fun updatePassword(password: String) {
        _password.value = password
    }
    
    fun updateName(name: String) {
        _name.value = name
    }
    
    fun checkAuthStatus() {
        viewModelScope.launch {
            // Legacy check (optional) - kept for explicit invocation
            _isLoggedIn.value = authRepository.isLoggedIn()
        }
    }
    
    fun login() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val result = authRepository.login(_email.value, _password.value)
            result.onSuccess {
                _isLoggedIn.value = true
                try {
                    // Nach erfolgreichem Login FCM-Token registrieren
                    notificationManager.initialize()
                } catch (_: Exception) { }
            }.onFailure { exception ->
                _error.value = exception.message ?: "Login fehlgeschlagen"
            }
            
            _isLoading.value = false
        }
    }
    
    fun register() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val result = authRepository.register(
                _email.value,
                _password.value,
                _name.value
            )
            result.onSuccess {
                _isLoggedIn.value = true
            }.onFailure { exception ->
                _error.value = exception.message ?: "Registrierung fehlgeschlagen"
            }
            
            _isLoading.value = false
        }
    }
    
    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _isLoggedIn.value = false
            clearForm()
        }
    }
    
    fun clearError() {
        _error.value = null
    }
    
    private fun clearForm() {
        _email.value = ""
        _password.value = ""
        _name.value = ""
    }
}
