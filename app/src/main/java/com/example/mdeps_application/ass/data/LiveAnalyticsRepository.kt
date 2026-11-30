package com.example.mdeps_application.ass.data

import com.example.mdeps_application.ass.data.remote.AnalyticsApiService
import com.example.mdeps_application.ass.data.remote.LiveAnalyticsSummaryDto
import com.example.mdeps_application.iam.domain.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class LiveAnalyticsSummary(
    val totalProjects: Int? = null,
    val projectsInProgress: Int? = null,
    val projectsAtRisk: Int? = null,
    val projectsCompleted: Int? = null,
    val projectsOnTrack: Int? = null,
    val activeCriticalRisks: Int? = null,
    val openTasks: Int? = null,
    val completedTasks: Int? = null,
    val globalProgress: Float? = null,
    val operativeEfficiency: Float? = null,
    val schedulePerformanceIndex: Float? = null,
    val costPerformanceIndex: Float? = null,
    val portfolioHealthPercent: Int? = null,
)

class LiveAnalyticsRepository(
    private val api: AnalyticsApiService,
    private val authRepository: AuthRepository,
) {
    private val refreshMutex = Mutex()
    private val _summary = MutableStateFlow<LiveAnalyticsSummary?>(null)
    val summary: StateFlow<LiveAnalyticsSummary?> = _summary.asStateFlow()

    suspend fun refresh(): Result<LiveAnalyticsSummary> = refreshMutex.withLock {
        runCatching {
            val userId = authRepository.observeUserProfile().first()
                ?.id?.toIntOrNull()
                ?: error("Authenticated userId is unavailable.")
            api.getLiveSummary(userId).toDomain().also { _summary.value = it }
        }
    }

    private fun LiveAnalyticsSummaryDto.toDomain(): LiveAnalyticsSummary = LiveAnalyticsSummary(
        totalProjects = totalProjects,
        projectsInProgress = projectsInProgress,
        projectsAtRisk = projectsAtRisk,
        projectsCompleted = projectsCompleted,
        projectsOnTrack = projectsOnTrack,
        activeCriticalRisks = activeCriticalRisks,
        openTasks = openTasks,
        completedTasks = completedTasks,
        globalProgress = globalProgress?.asRatio(),
        operativeEfficiency = operativeEfficiency?.let { if (it in 0f..1f) it * 100f else it },
        schedulePerformanceIndex = schedulePerformanceIndex,
        costPerformanceIndex = costPerformanceIndex,
        portfolioHealthPercent = portfolioHealthPercent,
    )

    private fun Float.asRatio(): Float = if (this > 1f) this / 100f else this
}
