package com.example.mdeps_application.testing

import com.example.mdeps_application.app.data.GovernancePolicies
import com.example.mdeps_application.app.data.GovernancePreferencesStore
import com.example.mdeps_application.ass.data.LiveAnalyticsRepository
import com.example.mdeps_application.ass.data.LiveAnalyticsSummary
import com.example.mdeps_application.gro.domain.Milestone
import com.example.mdeps_application.gro.domain.MilestoneRepository
import com.example.mdeps_application.gro.domain.Risk
import com.example.mdeps_application.gro.domain.RiskRepository
import com.example.mdeps_application.gro.domain.RiskSeverity
import com.example.mdeps_application.gro.domain.RiskStatus
import com.example.mdeps_application.pto.domain.Project
import com.example.mdeps_application.pto.domain.ProjectRepository
import com.example.mdeps_application.pto.domain.ProjectStatus
import com.example.mdeps_application.pto.domain.Task
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory streams; only repository boundaries are mocked, never ViewModel logic. */
class PortfolioFixture {
    val projects = MutableStateFlow<List<Project>>(emptyList())
    val tasks = MutableStateFlow<List<Task>>(emptyList())
    val risks = MutableStateFlow<List<Risk>>(emptyList())
    val milestones = MutableStateFlow<List<Milestone>>(emptyList())
    val policies = MutableStateFlow(GovernancePolicies())
    val remoteSummary = MutableStateFlow<LiveAnalyticsSummary?>(null)

    val projectRepository = mockk<ProjectRepository> {
        every { observeProjects() } returns projects
        every { observeAllTasks() } returns tasks
        every { observeActiveProjectCount() } returns projects.map { list ->
            list.count { it.status != ProjectStatus.COMPLETED }
        }
        every { observePendingTaskCount() } returns tasks.map { list -> list.count { !it.isCompleted } }
        every { observeTasksByProjectId(any()) } answers {
            val projectId = firstArg<Long>()
            tasks.map { list -> list.filter { it.projectId == projectId } }
        }
        coEvery { updateTask(any()) } coAnswers {
            val updated = firstArg<Task>()
            tasks.value = tasks.value.map { if (it.id == updated.id) updated else it }
        }
    }
    val riskRepository = mockk<RiskRepository> {
        every { observeAllRisks() } returns risks
    }
    val milestoneRepository = mockk<MilestoneRepository> {
        every { observeAllMilestones() } returns milestones
    }
    val preferencesStore = mockk<GovernancePreferencesStore> {
        every { observePolicies() } returns policies
        every { observeLastAuditAt() } returns MutableStateFlow<Long?>(null)
    }
    val liveAnalyticsRepository = mockk<LiveAnalyticsRepository> {
        every { summary } returns remoteSummary
        coEvery { refresh() } returns Result.failure(IllegalStateException("Offline test"))
    }
}

fun project(id: Long = 1, status: ProjectStatus = ProjectStatus.IN_PROGRESS) =
    Project(id, "Project $id", "Test project", status)

fun task(id: Long = 1, projectId: Long = 1, completed: Boolean = false, points: Int = 3) =
    Task(id, projectId, "Task $id", completed, evidencePhotoUri = null, storyPoints = points)

fun risk(id: Long, projectId: Long = 1, severity: RiskSeverity, status: RiskStatus = RiskStatus.IDENTIFIED) =
    Risk(id, projectId, "Risk $id", "Test risk", severity, status)
