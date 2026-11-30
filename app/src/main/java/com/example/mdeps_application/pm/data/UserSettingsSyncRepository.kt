package com.example.mdeps_application.pm.data

import com.example.mdeps_application.iam.domain.AuthRepository
import com.example.mdeps_application.pm.data.remote.UserSettingsApiService
import com.example.mdeps_application.pm.data.remote.UserSettingsDto
import com.example.mdeps_application.pm.domain.ProfileDigestFrequency
import com.example.mdeps_application.pm.domain.ProfileMethodology
import com.example.mdeps_application.pm.domain.ProfileOperationalPrefs
import com.example.mdeps_application.pm.domain.ProfileRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class UserSettingsSyncRepository(
    private val api: UserSettingsApiService,
    private val authRepository: AuthRepository,
    private val localRepository: ProfileRepository,
) {
    private val updateMutex = Mutex()

    suspend fun syncFromRemote(): Result<ProfileOperationalPrefs> = runCatching {
        val userId = currentUserId()
        api.getSettings(userId).toDomain(localRepository.observeOperationalPrefs().first()).also {
            localRepository.saveOperationalPrefs(it)
        }
    }

    suspend fun saveAndSync(prefs: ProfileOperationalPrefs): Result<Unit> = updateMutex.withLock {
        localRepository.saveOperationalPrefs(prefs)
        runCatching {
            val response = api.updateSettings(prefs.toDto(currentUserId()))
            if (!response.isSuccessful) error("User settings update failed with HTTP ${response.code()}")
            response.body()?.toDomain(prefs)?.let { localRepository.saveOperationalPrefs(it) }
            Unit
        }
    }

    private suspend fun currentUserId(): Int = authRepository.observeUserProfile().first()
        ?.id?.toIntOrNull()
        ?: error("Authenticated userId is unavailable.")

    private fun UserSettingsDto.toDomain(local: ProfileOperationalPrefs): ProfileOperationalPrefs = local.copy(
        timezoneKey = timeZone.ifBlank { local.timezoneKey },
        methodology = methodology.toMethodology(local.methodology),
        digest = summaryFrequency.toDigest(local.digest),
        darkStudioTheme = darkMode,
        languageTag = when (language.trim().lowercase()) {
            "es", "spanish", "español" -> "es"
            "en", "english", "inglés" -> "en"
            else -> local.languageTag
        },
    )

    private fun ProfileOperationalPrefs.toDto(userId: Int): UserSettingsDto = UserSettingsDto(
        userId = userId,
        timeZone = timezoneKey,
        methodology = methodology.name,
        summaryFrequency = digest.name,
        darkMode = darkStudioTheme,
        language = languageTag,
    )

    private fun String.toMethodology(fallback: ProfileMethodology): ProfileMethodology =
        runCatching { ProfileMethodology.valueOf(trim().uppercase()) }.getOrDefault(fallback)

    private fun String.toDigest(fallback: ProfileDigestFrequency): ProfileDigestFrequency =
        runCatching { ProfileDigestFrequency.valueOf(trim().uppercase()) }.getOrDefault(fallback)
}
