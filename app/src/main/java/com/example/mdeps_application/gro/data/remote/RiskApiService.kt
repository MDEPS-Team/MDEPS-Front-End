package com.example.mdeps_application.gro.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface RiskApiService {
    @GET("api/v1/risks")
    suspend fun getRisks(@Query("segment") segment: String): List<RiskDto>

    @POST("api/v1/risks")
    suspend fun createRisk(@Body risk: RiskDto): RiskDto

    @PUT("api/v1/risks/{id}")
    suspend fun updateRisk(@Path("id") id: Int, @Body risk: RiskDto): RiskDto

    @DELETE("api/v1/risks/{id}")
    suspend fun deleteRisk(@Path("id") id: Int): Response<Unit>
}

data class RiskDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("description") val description: String = "",
    @SerializedName("severity") val severity: String = "",
    @SerializedName("status") val status: String = "Open",
    @SerializedName("segment") val segment: String = "",
)
