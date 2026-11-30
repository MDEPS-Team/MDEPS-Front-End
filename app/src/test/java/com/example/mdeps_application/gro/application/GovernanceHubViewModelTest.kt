package com.example.mdeps_application.gro.application

import com.example.mdeps_application.R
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
class GovernanceHubViewModelTest : ViewModelTest() {
    private val fixture = PortfolioFixture()
    private fun viewModel() = track(GovernanceHubViewModel(fixture.preferencesStore, fixture.projectRepository,
        fixture.riskRepository, fixture.milestoneRepository))

    @Test
    fun `only unresolved high and critical severities count as violations and escalations`() = runTest {
        fixture.projects.value = listOf(project())
        val viewModel = viewModel()
        for (severity in RiskSeverity.entries) {
            for (status in RiskStatus.entries) {
                fixture.risks.value = listOf(risk(1, severity = severity, status = status))
                runCurrent()
                val expected = if (status != RiskStatus.RESOLVED &&
                    severity in setOf(RiskSeverity.HIGH, RiskSeverity.CRITICAL)) 1 else 0
                assertEquals("$severity / $status", expected, viewModel.uiState.value.criticalViolations)
                assertEquals("$severity / $status", expected, viewModel.uiState.value.escalations.size)
            }
        }
    }

    @Test
    fun `escalations group qualifying risks by project and exclude low severity projects`() = runTest {
        fixture.projects.value = listOf(project(1), project(2), project(3))
        fixture.risks.value = listOf(risk(1, severity = RiskSeverity.HIGH), risk(2, severity = RiskSeverity.CRITICAL),
            risk(3, 2, RiskSeverity.LOW), risk(4, 3, RiskSeverity.HIGH, RiskStatus.RESOLVED))
        val viewModel = viewModel()
        runCurrent()
        assertEquals(2, viewModel.uiState.value.criticalViolations)
        assertEquals(GovernanceEscalation(1, project().name, R.string.gro_escalation_risks, 2),
            viewModel.uiState.value.escalations.single())
    }

    @Test
    fun `resolving high risk removes escalation and restores compliance`() = runTest {
        fixture.projects.value = listOf(project())
        fixture.risks.value = listOf(risk(1, severity = RiskSeverity.HIGH))
        val viewModel = viewModel()
        runCurrent()
        val previousCompliance = viewModel.uiState.value.compliancePercent
        fixture.risks.value = fixture.risks.value.map { it.copy(status = RiskStatus.RESOLVED) }
        runCurrent()
        assertEquals(0, viewModel.uiState.value.criticalViolations)
        assertTrue(viewModel.uiState.value.escalations.isEmpty())
        assertTrue(viewModel.uiState.value.compliancePercent > previousCompliance)
    }

    @Test
    fun `at risk project still escalates pending work without qualifying risks`() = runTest {
        fixture.projects.value = listOf(project(status = ProjectStatus.AT_RISK))
        fixture.tasks.value = listOf(task(), task(2, completed = true))
        fixture.risks.value = listOf(risk(1, severity = RiskSeverity.LOW))
        val viewModel = viewModel()
        runCurrent()
        assertEquals(GovernanceEscalation(1, project().name, R.string.gro_escalation_tasks, 1),
            viewModel.uiState.value.escalations.single())
        assertEquals(1, viewModel.uiState.value.criticalViolations) // Budget guardrail, not the LOW risk.
    }

    @Test
    fun `empty portfolio has no risk violations or escalations`() = runTest {
        val viewModel = viewModel()
        runCurrent()
        assertEquals(0, viewModel.uiState.value.criticalViolations)
        assertTrue(viewModel.uiState.value.escalations.isEmpty())
    }
}
