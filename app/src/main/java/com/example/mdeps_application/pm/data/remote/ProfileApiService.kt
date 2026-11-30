package com.example.mdeps_application.pm.data.remote

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.Response

interface ProfileApiService {
    @GET("api/v1/profiles/user/{userId}")
    suspend fun getByUserId(@Path("userId") userId: Int): ProfileResourceDto

    @GET("api/v1/profiles")
    suspend fun getByEmail(@Query("email") email: String): JsonElement

    @PATCH("api/v1/profiles/{id}")
    suspend fun update(@Path("id") id: Int, @Body request: UpdateProfileRequestDto): Response<ProfileResourceDto>
}

data class ProfileResourceDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("role") val role: String = "",
    @SerializedName("email") val email: String = "",
    @SerializedName("department") val department: String = "",
    @SerializedName("bio") val bio: String = "",
    @SerializedName("certifications") val certifications: List<String> = emptyList(),
    @SerializedName("location") val location: String = "",
    @SerializedName("dateOfBirth") val dateOfBirth: String? = null,
    @SerializedName("avatar") val avatar: String? = null,
)

data class UpdateProfileRequestDto(
    @SerializedName("name") val name: String?,
    @SerializedName("role") val role: String?,
    @SerializedName("email") val email: String?,
    @SerializedName("department") val department: String?,
    @SerializedName("bio") val bio: String?,
    @SerializedName("certifications") val certifications: List<String>?,
    @SerializedName("location") val location: String?,
    @SerializedName("dateOfBirth") val dateOfBirth: String?,
)
