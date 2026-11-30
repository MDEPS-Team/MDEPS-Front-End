package com.example.mdeps_application.iam.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.mdeps_application.iam.domain.AuthRepository
import com.example.mdeps_application.iam.domain.Credentials
import com.example.mdeps_application.iam.domain.EmailPolicy
import com.example.mdeps_application.iam.domain.PasswordPolicy
import com.example.mdeps_application.iam.domain.PmoRole
import com.example.mdeps_application.iam.domain.RegistrationDraft
import com.example.mdeps_application.iam.domain.Token
import com.example.mdeps_application.iam.domain.User
import com.example.mdeps_application.iam.data.remote.AuthApiService
import com.example.mdeps_application.iam.data.remote.LoginRequestDto
import com.example.mdeps_application.iam.data.remote.SignUpRequestDto
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import retrofit2.HttpException

class DataStoreAuthRepository(
    private val dataStore: DataStore<Preferences>,
    private val apiService: AuthApiService,
) : AuthRepository {

    override suspend fun login(credentials: Credentials): Result<User> {
        if (credentials.email.isBlank() || credentials.password.isBlank()) {
            return Result.failure(IllegalArgumentException("Email and password are required."))
        }
        return runCatching {
            val requestedUsername = credentials.email.trim()
            val response = apiService.login(LoginRequestDto(requestedUsername, credentials.password))
            val accessToken = response.resolvedToken()
            require(accessToken.isNotBlank()) { "Login response did not include a token." }
            val resolvedUsername = response.username?.trim().orEmpty().ifBlank { requestedUsername }
            val user = User(
                id = response.userId?.trim().orEmpty()
                    .ifBlank { response.id?.trim().orEmpty() }
                    .ifBlank { "usr-${resolvedUsername.lowercase().hashCode().toUInt()}" },
                email = response.email?.trim().orEmpty()
                    .ifBlank { requestedUsername.takeIf { it.contains('@') }.orEmpty() },
                name = response.fullName?.trim().orEmpty()
                    .ifBlank { response.name?.trim().orEmpty() }
                    .ifBlank { resolvedUsername.substringBefore('@').replace('.', ' ') },
                role = response.role?.trim().orEmpty().ifBlank { ROLE_PROJECT_LEADER },
                avatarUrl = observeUserProfile().first()?.avatarUrl,
            )
            saveToken(Token(accessToken = accessToken, refreshToken = accessToken))
            saveUserProfile(user)
            user
        }
    }

    override suspend fun register(draft: RegistrationDraft): Result<User> {
        if (draft.fullName.isBlank() || !EmailPolicy.isValid(draft.email)) {
            return Result.failure(IllegalArgumentException("Incomplete registration data."))
        }
        if (!PasswordPolicy.isAcceptable(draft.password)) {
            return Result.failure(IllegalArgumentException("Password does not meet the policy."))
        }
        val role = when (draft.role) {
            PmoRole.ENTERPRISE_OWNER -> ROLE_ENTERPRISE_OWNER
            else -> ROLE_PROJECT_LEADER
        }
        return runCatching {
            val email = draft.email.trim()
            val username = draft.backendUsername
            val dateOfBirth = LocalDate.of(
                draft.birthYear.toInt(),
                draft.birthMonth.toInt(),
                draft.birthDay.toInt(),
            ).toString()
            val response = apiService.signUp(
                SignUpRequestDto(
                    fullName = draft.fullName,
                    username = username,
                    role = role,
                    dateOfBirth = dateOfBirth,
                    email = email,
                    password = draft.password,
                    confirmPassword = draft.confirmPassword,
                ),
            )
            if (!response.isSuccessful) throw HttpException(response)
            login(Credentials(email = username, password = draft.password)).getOrThrow().let { user ->
                if (user.email.isBlank()) user.copy(email = email) else user
            }.also { saveUserProfile(it) }
        }
    }

    override suspend fun requestPasswordReset(email: String): Result<Unit> {
        delay(MOCK_NETWORK_DELAY_MS)
        return if (EmailPolicy.isValid(email)) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("Invalid email."))
        }
    }

    override suspend fun verifyResetCode(email: String, code: String): Result<Unit> {
        delay(MOCK_NETWORK_DELAY_MS)
        // Mock: cualquier código numérico de 6 dígitos es válido.
        return if (code.length == RESET_CODE_LENGTH && code.all { it.isDigit() }) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("Invalid code."))
        }
    }

    override suspend fun resetPassword(email: String, code: String, newPassword: String): Result<Unit> {
        delay(MOCK_NETWORK_DELAY_MS)
        return if (PasswordPolicy.isAcceptable(newPassword)) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("Password does not meet the policy."))
        }
    }

    override suspend fun saveToken(token: Token) {
        dataStore.edit { preferences ->
            preferences[KEY_ACCESS_TOKEN] = token.accessToken
            preferences[KEY_REFRESH_TOKEN] = token.refreshToken
        }
    }

    override fun getToken(): Flow<Token?> =
        dataStore.data.map { preferences ->
            val access = preferences[KEY_ACCESS_TOKEN]
            val refresh = preferences[KEY_REFRESH_TOKEN]
            when {
                access.isNullOrBlank() || refresh.isNullOrBlank() -> null
                else -> Token(accessToken = access, refreshToken = refresh)
            }
        }

    override suspend fun saveUserProfile(user: User) {
        dataStore.edit { preferences ->
            preferences[KEY_USER_ID] = user.id
            preferences[KEY_USER_EMAIL] = user.email
            preferences[KEY_USER_NAME] = user.name
            preferences[KEY_USER_ROLE] = user.role
            preferences[KEY_USER_DEPARTMENT] = user.department
            preferences[KEY_USER_BIO] = user.bio
            preferences[KEY_USER_CERTIFICATIONS] = user.certifications.joinToString(CERTIFICATION_SEPARATOR)
            preferences[KEY_USER_LOCATION] = user.location
            user.dateOfBirth?.let { preferences[KEY_USER_DATE_OF_BIRTH] = it }
            user.profileId?.let { preferences[KEY_PROFILE_ID] = it.toString() }
                ?: preferences.remove(KEY_PROFILE_ID)
            val avatar = user.avatarUrl
            if (!avatar.isNullOrBlank()) {
                preferences[KEY_AVATAR_URI] = avatar
            }
        }
    }

    override fun observeUserProfile(): Flow<User?> =
        dataStore.data.map { preferences ->
            val id = preferences[KEY_USER_ID] ?: return@map null
            User(
                id = id,
                email = preferences[KEY_USER_EMAIL].orEmpty(),
                name = preferences[KEY_USER_NAME].orEmpty(),
                role = preferences[KEY_USER_ROLE].orEmpty(),
                avatarUrl = preferences[KEY_AVATAR_URI],
                department = preferences[KEY_USER_DEPARTMENT].orEmpty(),
                bio = preferences[KEY_USER_BIO].orEmpty(),
                certifications = preferences[KEY_USER_CERTIFICATIONS]
                    ?.split(CERTIFICATION_SEPARATOR)
                    ?.filter { it.isNotBlank() }
                    .orEmpty(),
                location = preferences[KEY_USER_LOCATION].orEmpty(),
                dateOfBirth = preferences[KEY_USER_DATE_OF_BIRTH],
                profileId = preferences[KEY_PROFILE_ID]?.toIntOrNull(),
            )
        }

    override suspend fun saveProfileAvatarUri(uri: String) {
        dataStore.edit { preferences ->
            preferences[KEY_AVATAR_URI] = uri
        }
    }

    override suspend fun updateUserEmail(email: String) {
        val trimmed = email.trim()
        require(trimmed.isNotBlank()) { "Email is required." }
        dataStore.edit { preferences ->
            preferences[KEY_USER_EMAIL] = trimmed
        }
    }

    override suspend fun clearSession() {
        // La cuenta enlazada a la huella se conserva a propósito: es lo que permite volver a entrar.
        dataStore.edit { preferences ->
            preferences.remove(KEY_ACCESS_TOKEN)
            preferences.remove(KEY_REFRESH_TOKEN)
        }
    }

    override suspend fun enableBiometricLogin(username: String, password: String) {
        val user = username.trim()
        require(user.isNotBlank() && password.isNotBlank()) { "Username and password are required." }
        val secret = KeystoreSecretCipher.encrypt(password)
        dataStore.edit { preferences ->
            preferences[KEY_BIOMETRIC_USERNAME] = user
            preferences[KEY_BIOMETRIC_SECRET] = secret
        }
    }

    override fun observeBiometricUsername(): Flow<String?> =
        dataStore.data.map { preferences ->
            preferences[KEY_BIOMETRIC_USERNAME]?.takeIf { preferences[KEY_BIOMETRIC_SECRET] != null }
        }

    override suspend fun loginWithBiometricCredentials(): Result<User> {
        val preferences = dataStore.data.first()
        val username = preferences[KEY_BIOMETRIC_USERNAME]
        val secret = preferences[KEY_BIOMETRIC_SECRET]
        if (username.isNullOrBlank() || secret.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Biometric sign in is not enabled for any account."))
        }
        val password = runCatching { KeystoreSecretCipher.decrypt(secret) }.getOrElse {
            // Clave del Keystore inválida (p. ej. se restauró un backup en otro equipo): pedir reactivar.
            dataStore.edit { it.remove(KEY_BIOMETRIC_SECRET) }
            return Result.failure(IllegalStateException("Biometric sign in must be enabled again."))
        }
        return login(Credentials(email = username, password = password))
    }

    companion object {
        const val RESET_CODE_LENGTH = 6
        private const val MOCK_NETWORK_DELAY_MS = 800L
        private const val CERTIFICATION_SEPARATOR = "\u001F"
        private const val ROLE_PROJECT_LEADER = "Project Leader"
        private const val ROLE_ENTERPRISE_OWNER = "Enterprise Owner"

        private val KEY_ACCESS_TOKEN = stringPreferencesKey("access_token")
        private val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        private val KEY_USER_ID = stringPreferencesKey("profile_user_id")
        private val KEY_USER_EMAIL = stringPreferencesKey("profile_user_email")
        private val KEY_USER_NAME = stringPreferencesKey("profile_user_name")
        private val KEY_USER_ROLE = stringPreferencesKey("profile_user_role")
        private val KEY_AVATAR_URI = stringPreferencesKey("profile_avatar_uri")
        private val KEY_USER_DEPARTMENT = stringPreferencesKey("profile_user_department")
        private val KEY_USER_BIO = stringPreferencesKey("profile_user_bio")
        private val KEY_USER_CERTIFICATIONS = stringPreferencesKey("profile_user_certifications")
        private val KEY_USER_LOCATION = stringPreferencesKey("profile_user_location")
        private val KEY_USER_DATE_OF_BIRTH = stringPreferencesKey("profile_user_date_of_birth")
        private val KEY_PROFILE_ID = stringPreferencesKey("profile_resource_id")
        private val KEY_BIOMETRIC_USERNAME = stringPreferencesKey("biometric_username")
        private val KEY_BIOMETRIC_SECRET = stringPreferencesKey("biometric_secret")

        private val MOCK_USER = User(
            id = "usr-ent-88492",
            email = "alex.vance@enterprise.com",
            name = "Alejandro Vance Rivas",
            role = "Senior Delivery & PMO Director",
            avatarUrl = null,
        )
    }
}
