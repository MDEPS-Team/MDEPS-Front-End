package com.example.mdeps_application.pto.application

import com.example.mdeps_application.ass.data.LiveAnalyticsSummary
import com.example.mdeps_application.gro.domain.Milestone
import com.example.mdeps_application.pto.domain.ProjectStatus
import com.example.mdeps_application.testing.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PtoViewModelTest : ViewModelTest() {
    private val fixture = PortfolioFixture()
    private fun viewModel() = track(PtoViewModel(fixture.projectRepository, fixture.riskRepository,
        fixture.milestoneRepository, fixture.liveAnalyticsRepository))

    @Test
    fun `empty portfolio has zero progress and counters`() = runTest {
        val viewModel = viewModel()
        runCurrent()
        assertEquals(PortfolioDashboard(), viewModel.portfolioDashboard.value)
        assertEquals(HomePortfolioMetrics(), viewModel.homeMetrics.value)
    }

    @Test
    fun `progress is computed per project and averaged including projects without tasks`() = runTest {
        fixture.projects.value = listOf(project(1), project(2, ProjectStatus.PLANNING), project(3, ProjectStatus.AT_RISK),
            project(4, ProjectStatus.COMPLETED))
        fixture.tasks.value = listOf(task(1, completed = true), task(2), task(3, 3, completed = true),
            task(4, 4, completed = true), task(5, 999, completed = true))
        val viewModel = viewModel()
        runCurrent()
        val state = viewModel.portfolioDashboard.value
        assertEquals(listOf(0.5f, 0f, 1f, 1f), state.items.map { it.progress })
        assertEquals(listOf(2, 0, 1, 1), state.items.map { it.totalTaskCount })
        assertEquals(listOf(1, 0, 0, 0), state.items.map { it.pendingTaskCount })
        assertEquals(0.625f, state.globalProgress, 0.0001f)
        assertEquals(1, state.inProgressCount)
        assertEquals(1, state.planningCount)
        assertEquals(1, state.atRiskCount)
        assertEquals(1, state.completedCount)
    }

    @Test
    fun `task changes recompute project progress`() = runTest {
        fixture.projects.value = listOf(project())
        fixture.tasks.value = listOf(task(), task(2))
        val viewModel = viewModel()
        runCurrent()
        assertEquals(0f, viewModel.portfolioDashboard.value.globalProgress, 0f)
        fixture.tasks.value = listOf(task(completed = true), task(2))
        runCurrent()
        assertEquals(0.5f, viewModel.portfolioDashboard.value.globalProgress, 0f)
        assertEquals(1, viewModel.homeMetrics.value.pendingTaskCount)
    }

    @Test
    fun `detail selection scopes tasks and switching cancels previous subscription`() = runTest {
        fixture.projects.value = listOf(project(1), project(2))
        fixture.tasks.value = listOf(task(1), task(2, 2), task(3, 999))
        val viewModel = viewModel()
        viewModel.loadProjectDetails(1)
        runCurrent()
        assertEquals(project(1), viewModel.projectDetailState.value.project)
        assertEquals(listOf(task(1)), viewModel.projectDetailState.value.tasks)
        viewModel.loadProjectDetails(2)
        runCurrent()
        fixture.tasks.value = fixture.tasks.value + task(4, 1)
        runCurrent()
        assertEquals(project(2), viewModel.projectDetailState.value.project)
        assertEquals(listOf(task(2, 2)), viewModel.projectDetailState.value.tasks)
        viewModel.clearProjectDetails()
        fixture.tasks.value = fixture.tasks.value + task(5, 2)
        runCurrent()
        assertEquals(ProjectDetailUiState(), viewModel.projectDetailState.value)
    }

    @Test
    fun `unknown project produces empty details`() = runTest {
        fixture.projects.value = listOf(project())
        val viewModel = viewModel()
        viewModel.loadProjectDetails(99)
        runCurrent()
        assertEquals(ProjectDetailUiState(), viewModel.projectDetailState.value)
    }

    @Test
    fun `milestone digest excludes orphan projects and orders next four pending milestones`() = runTest {
        fixture.projects.value = listOf(project())
        fixture.milestones.value = (1L..6L).reversed().map {
            Milestone(it, 1, "Gate $it", it * 1000, isReached = it == 6L)
        } + Milestone(7, 999, "Orphan", 0, false)
        val viewModel = viewModel()
        runCurrent()
        val digest = viewModel.milestoneDigest.value
        assertEquals(6, digest.total)
        assertEquals(1, digest.reached)
        assertEquals(5, digest.pending)
        assertEquals(1f / 6, digest.reachedRate, 0.0001f)
        assertEquals(listOf(1L, 2L, 3L, 4L), digest.upcoming.map { it.milestone.id })
        assertTrue(digest.upcoming.all { it.projectName == project().name })
    }

    @Test
    fun `partial remote summary overrides supplied metrics and retains local progress items`() = runTest {
        fixture.projects.value = listOf(project())
        fixture.tasks.value = listOf(task(completed = true))
        fixture.remoteSummary.value = LiveAnalyticsSummary(totalProjects = 10, projectsCompleted = 4, globalProgress = 0.3f)
        val viewModel = viewModel()
        runCurrent()
        assertEquals(6, viewModel.homeMetrics.value.activeProjectCount)
        assertEquals(0, viewModel.homeMetrics.value.pendingTaskCount)
        assertEquals(0.3f, viewModel.portfolioDashboard.value.globalProgress, 0f)
        assertEquals(1f, viewModel.portfolioDashboard.value.items.single().progress, 0f)
    }
}
