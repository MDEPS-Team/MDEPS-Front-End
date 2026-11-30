package com.example.mdeps_application.ass.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

interface AnalyticsApiService {
    @GET("api/v1/analytics/live-summary")
    suspend fun getLiveSummary(@Query("userId") userId: Int): LiveAnalyticsSummaryDto
}

data class LiveAnalyticsSummaryDto(
    @SerializedName("totalProjects") val totalProjects: Int? = null,
    @SerializedName(value = "projectsInProgress", alternate = ["activeProjects"])
    val projectsInProgress: Int? = null,
    @SerializedName(value = "projectsAtRisk", alternate = ["atRiskProjects"])
    val projectsAtRisk: Int? = null,
    @SerializedName(value = "projectsCompleted", alternate = ["completedProjects"])
    val projectsCompleted: Int? = null,
    @SerializedName("projectsOnTrack") val projectsOnTrack: Int? = null,
    @SerializedName(value = "activeCriticalRisks", alternate = ["criticalRisks"])
    val activeCriticalRisks: Int? = null,
    @SerializedName("openTasks") val openTasks: Int? = null,
    @SerializedName("completedTasks") val completedTasks: Int? = null,
    @SerializedName("globalProgress") val globalProgress: Float? = null,
    @SerializedName(value = "operativeEfficiency", alternate = ["efficiency"])
    val operativeEfficiency: Float? = null,
    @SerializedName(value = "schedulePerformanceIndex", alternate = ["spi"])
    val schedulePerformanceIndex: Float? = null,
    @SerializedName(value = "costPerformanceIndex", alternate = ["cpi"])
    val costPerformanceIndex: Float? = null,
    @SerializedName("portfolioHealthPercent") val portfolioHealthPercent: Int? = null,
)
