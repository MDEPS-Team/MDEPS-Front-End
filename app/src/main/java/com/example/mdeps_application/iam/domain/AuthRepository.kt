package com.example.mdeps_application.iam.domain

import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun login(credentials: Credentials): Result<User>

    /** Alta de cuenta corporativa a partir del borrador completo del registro. */
    suspend fun register(draft: RegistrationDraft): Result<User>

    /** Envía un código de verificación al correo indicado. */
    suspend fun requestPasswordReset(email: String): Result<Unit>

    suspend fun verifyResetCode(email: String, code: String): Result<Unit>

    suspend fun resetPassword(email: String, code: String, newPassword: String): Result<Unit>

    suspend fun saveToken(token: Token)

    fun getToken(): Flow<Token?>

    suspend fun saveUserProfile(user: User)

    fun observeUserProfile(): Flow<User?>

    suspend fun saveProfileAvatarUri(uri: String)

    suspend fun updateUserEmail(email: String)

    suspend fun clearSession()

    /**
     * Enlaza la huella del dispositivo a esta cuenta: guarda usuario y contraseña cifrados para
     * que el inicio con huella entre a esta cuenta aunque se haya cerrado sesión.
     * Reemplaza la cuenta enlazada anteriormente.
     */
    suspend fun enableBiometricLogin(username: String, password: String)

    /** Usuario enlazado al inicio con huella, o null si nadie lo activó en este dispositivo. */
    fun observeBiometricUsername(): Flow<String?>

    /** Inicia sesión con la cuenta enlazada a la huella (pedir la huella antes es tarea de la UI). */
    suspend fun loginWithBiometricCredentials(): Result<User>
}
