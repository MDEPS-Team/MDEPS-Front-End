package com.example.mdeps_application.ass.application

import com.example.mdeps_application.ass.data.LiveAnalyticsSummary
import com.example.mdeps_application.gro.domain.Milestone
import com.example.mdeps_application.gro.domain.RiskSeverity
import com.example.mdeps_application.gro.domain.RiskStatus
import com.example.mdeps_application.pto.domain.ProjectStatus
import com.example.mdeps_application.testing.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModelTest : ViewModelTest() {
    private val fixture = PortfolioFixture()
    private fun viewModel() = track(AnalyticsViewModel(fixture.projectRepository, fixture.riskRepository,
        fixture.milestoneRepository, fixture.liveAnalyticsRepository))

    @Test
    fun `empty offline portfolio supplies finite zero KPIs and minimum budget fallback`() = runTest {
        val viewModel = viewModel()
        runCurrent()
        val state = viewModel.uiState.value
        assertEquals(0, state.totalProjects)
        assertEquals(0, state.openTasks)
        assertEquals(0, state.completedTasks)
        assertEquals(0, state.activeCriticalRisks)
        assertEquals(0f, state.operativeEfficiency, 0f)
        assertEquals(0f, state.globalProgress, 0f)
        assertEquals(0, state.portfolioHealthPercent)
        assertNull(state.topRiskInsight)
        assertTrue(state.projectsWithHighRisks.isEmpty())
        assertEquals(List(5) { 0f }, state.efficiencyTrend)
        assertEquals(0.85f, state.schedulePerformanceIndex, 0.0001f)
        assertEquals(0.86f, state.costPerformanceIndex, 0.0001f)
        assertEquals(80_000, state.budgetTotalUsd)
        assertEquals(listOf(0, 0, 0, 100), state.budgetSlices.map { it.percent })
        assertTrue(state.capacityRows.all { it.loadPercent == 0 && !it.overload })
    }

    @Test
    fun `local KPIs use task completion project status and unresolved high risks`() = runTest {
        fixture.projects.value = listOf(project(1), project(2), project(3, ProjectStatus.AT_RISK),
            project(4, ProjectStatus.COMPLETED))
        fixture.tasks.value = listOf(task(1, completed = true), task(2), task(3, 2, completed = true),
            task(4, 3), task(5, 999, completed = true))
        fixture.risks.value = listOf(risk(1, 2, RiskSeverity.HIGH), risk(2, 1, RiskSeverity.CRITICAL, RiskStatus.RESOLVED),
            risk(3, 1, RiskSeverity.LOW), risk(4, 999, RiskSeverity.CRITICAL))
        val viewModel = viewModel()
        runCurrent()
        val state = viewModel.uiState.value
        assertEquals(50f, state.operativeEfficiency, 0.0001f)
        assertEquals(0.5f, state.globalProgress, 0.0001f)
        assertEquals(2, state.openTasks)
        assertEquals(2, state.completedTasks)
        assertEquals(4, state.totalProjects)
        assertEquals(2, state.projectsInProgress)
        assertEquals(1, state.projectsAtRisk)
        assertEquals(1, state.projectsCompleted)
        assertEquals(1, state.projectsOnTrack)
        assertEquals(1, state.projectsModerateExposure)
        assertEquals(1, state.activeCriticalRisks)
        assertEquals(ProjectRiskAlert(2, project(2).name, 1), state.topRiskInsight)
        assertEquals(25, state.portfolioHealthPercent)
        assertEquals(0.95f, state.schedulePerformanceIndex, 0.0001f)
        assertEquals(0.95f, state.costPerformanceIndex, 0.0001f)
        assertEquals(320_000, state.budgetTotalUsd)
    }

    @Test
    fun `milestones in selected period scope project KPIs and blend milestone progress`() = runTest {
        val yesterday = System.currentTimeMillis() - 86_400_000L
        fixture.projects.value = listOf(project(1), project(2))
        fixture.tasks.value = listOf(task(1, completed = true), task(2, 2))
        fixture.milestones.value = listOf(Milestone(1, 1, "Gate", yesterday, false))
        val viewModel = viewModel()
        runCurrent()
        assertEquals(1, viewModel.uiState.value.totalProjects)
        assertEquals(100f, viewModel.uiState.value.operativeEfficiency, 0f)
        assertEquals(0.5f, viewModel.uiState.value.globalProgress, 0f)
        assertEquals(0, viewModel.uiState.value.openTasks)
    }

    @Test
    fun `milestones alone drive progress when no tasks exist`() = runTest {
        val yesterday = System.currentTimeMillis() - 86_400_000L
        fixture.projects.value = listOf(project())
        fixture.milestones.value = listOf(Milestone(1, 1, "Reached", yesterday, true),
            Milestone(2, 1, "Pending", yesterday, false))
        val viewModel = viewModel()
        runCurrent()
        assertEquals(0.5f, viewModel.uiState.value.globalProgress, 0f)
        assertEquals(0f, viewModel.uiState.value.operativeEfficiency, 0f)
        assertEquals(1f, viewModel.uiState.value.schedulePerformanceIndex, 0.0001f)
    }

    @Test
    fun `missing period milestones fall back to whole portfolio`() = runTest {
        fixture.projects.value = listOf(project(1), project(2))
        fixture.tasks.value = listOf(task(completed = true), task(2, 2))
        fixture.milestones.value = listOf(Milestone(1, 1, "Old gate", 0, true))
        val viewModel = viewModel()
        runCurrent()
        assertEquals(2, viewModel.uiState.value.totalProjects)
        assertEquals(0.75f, viewModel.uiState.value.globalProgress, 0f)
    }

    @Test
    fun `partial remote summary overrides available metrics and null restores local fallback`() = runTest {
        fixture.projects.value = listOf(project())
        fixture.tasks.value = listOf(task(completed = true), task(2))
        val viewModel = viewModel()
        runCurrent()
        fixture.remoteSummary.value = LiveAnalyticsSummary(operativeEfficiency = 75f, totalProjects = 12,
            openTasks = 9, globalProgress = 0f)
        runCurrent()
        assertEquals(75f, viewModel.uiState.value.operativeEfficiency, 0f)
        assertEquals(12, viewModel.uiState.value.totalProjects)
        assertEquals(9, viewModel.uiState.value.openTasks)
        assertEquals(0f, viewModel.uiState.value.globalProgress, 0f)
        assertEquals(1, viewModel.uiState.value.completedTasks)
        fixture.remoteSummary.value = null
        runCurrent()
        assertEquals(50f, viewModel.uiState.value.operativeEfficiency, 0f)
        assertEquals(1, viewModel.uiState.value.totalProjects)
        assertEquals(0.5f, viewModel.uiState.value.globalProgress, 0f)
    }

    @Test
    fun `repository updates recompute KPIs and period selection is reflected in state`() = runTest {
        fixture.projects.value = listOf(project())
        fixture.tasks.value = listOf(task())
        val viewModel = viewModel()
        runCurrent()
        fixture.tasks.value = listOf(task(completed = true))
        viewModel.setAnalyticsPeriod(AnalyticsPeriod.QUARTER)
        runCurrent()
        assertEquals(AnalyticsPeriod.QUARTER, viewModel.uiState.value.selectedPeriod)
        assertEquals(100f, viewModel.uiState.value.operativeEfficiency, 0f)
        assertEquals(0, viewModel.uiState.value.openTasks)
    }
}
