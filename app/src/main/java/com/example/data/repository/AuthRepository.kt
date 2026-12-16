package com.example.data.repository

import com.example.data.local.PreferencesManager
import com.example.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

sealed interface AuthResult {
    data class Success(val profile: UserProfile) : AuthResult
    data class Failure(val message: String) : AuthResult
}

/** Local-only account state. Cloud authentication has been removed. */
class AuthRepository(private val preferencesManager: PreferencesManager) {
    val currentUser: Flow<UserProfile?> = preferencesManager.userProfileFlow

    suspend fun login(email: String, password: String): AuthResult =
        AuthResult.Failure("Online accounts are disabled. Continue as Guest to use the app locally.")

    suspend fun register(email: String, password: String, displayName: String): AuthResult =
        AuthResult.Failure("Account registration is disabled. Continue as Guest to use the app locally.")

    suspend fun continueAsGuest() = preferencesManager.setGuestMode()

    suspend fun logout() = preferencesManager.setGuestMode()
}
