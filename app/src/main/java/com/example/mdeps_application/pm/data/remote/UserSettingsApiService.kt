package com.example.mdeps_application.pm.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Query

interface UserSettingsApiService {
    @GET("api/v1/user-settings")
    suspend fun getSettings(@Query("userId") userId: Int): UserSettingsDto

    @PUT("api/v1/user-settings")
    suspend fun updateSettings(@Body settings: UserSettingsDto): Response<UserSettingsDto>
}

data class UserSettingsDto(
    @SerializedName("userId") val userId: Int = 0,
    @SerializedName("timeZone") val timeZone: String = "",
    @SerializedName("methodology") val methodology: String = "",
    @SerializedName("summaryFrequency") val summaryFrequency: String = "",
    @SerializedName("darkMode") val darkMode: Boolean = false,
    @SerializedName("language") val language: String = "",
)
