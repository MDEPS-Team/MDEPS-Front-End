package com.example.mdeps_application.pm.data

import com.example.mdeps_application.iam.domain.AuthRepository
import com.example.mdeps_application.iam.domain.User
import com.example.mdeps_application.pm.data.remote.ProfileApiService
import com.example.mdeps_application.pm.data.remote.ProfileResourceDto
import com.example.mdeps_application.pm.data.remote.UpdateProfileRequestDto
import com.google.gson.Gson
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.first

class RemoteProfileSyncRepository(
    private val api: ProfileApiService,
    private val authRepository: AuthRepository,
) {
    suspend fun sync(userId: Int, email: String): Result<User> = runCatching {
        val currentUser = authRepository.observeUserProfile().first()
        val profile = runCatching { api.getByUserId(userId) }.getOrElse {
            val payload = api.getByEmail(email.trim())
            val profileElement = when {
                payload.isJsonArray -> payload.asJsonArray.firstOrNull()
                payload.isJsonObject && payload.asJsonObject.has("content") ->
                    payload.asJsonObject.getAsJsonArray("content").firstOrNull()
                else -> payload
            } ?: error("Profile not found for $email")
            Gson().fromJson(profileElement, ProfileResourceDto::class.java)
        }
        profile.toUser(currentUser).also {
            authRepository.saveUserProfile(it)
        }
    }

    suspend fun update(user: User, editedDateOfBirth: LocalDate? = null): Result<User> = runCatching {
        val id = user.profileId ?: error("Profile resource id is unavailable.")
        val request = UpdateProfileRequestDto(
            name = user.name,
            role = user.role,
            email = user.email,
            department = user.department,
            bio = user.bio,
            certifications = user.certifications,
            location = user.location,
            dateOfBirth = editedDateOfBirth?.format(PROFILE_DATE_FORMAT),
        )
        val response = api.update(id, request)
        if (!response.isSuccessful) error("Profile update failed with HTTP ${response.code()}")
        response.body()?.toUser(user)?.also { authRepository.saveUserProfile(it) }
            ?: user.also { authRepository.saveUserProfile(it) }
    }

    private fun ProfileResourceDto.toUser(current: User?): User = User(
        id = current?.id ?: id.toString(),
        email = email,
        name = name,
        role = role,
        avatarUrl = current?.avatarUrl ?: avatar,
        department = department,
        bio = bio,
        certifications = certifications,
        location = location,
        dateOfBirth = dateOfBirth,
        profileId = id,
    )

    private companion object {
        val PROFILE_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    }
}
