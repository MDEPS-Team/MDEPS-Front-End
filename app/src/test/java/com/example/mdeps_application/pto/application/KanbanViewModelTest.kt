package com.example.mdeps_application.pto.application

import com.example.mdeps_application.pto.domain.TaskStatus
import com.example.mdeps_application.testing.*
import io.mockk.coVerify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KanbanViewModelTest : ViewModelTest() {
    private val fixture = PortfolioFixture()

    private fun TestScope.board(): KanbanViewModel {
        val viewModel = track(KanbanViewModel(fixture.projectRepository))
        // stateIn(WhileSubscribed) only computes while a collector is active.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        runCurrent()
        return viewModel
    }

    @Test
    fun `empty board loads all columns with zero completion`() = runTest {
        val viewModel = board()
        assertTrue(viewModel.uiState.value.isLoaded)
        assertEquals(TaskStatus.entries.toSet(), viewModel.uiState.value.columns.keys)
        assertTrue(viewModel.uiState.value.columns.values.all { it.isEmpty() })
        assertEquals(0f, viewModel.uiState.value.velocity, 0f)
    }

    @Test
    fun `task moves through todo in progress review done and back to todo`() = runTest {
        fixture.projects.value = listOf(project())
        fixture.tasks.value = listOf(task())
        val viewModel = board()
        for (target in listOf(TaskStatus.IN_PROGRESS, TaskStatus.REVIEW, TaskStatus.DONE, TaskStatus.TODO)) {
            val before = fixture.tasks.value.single()
            viewModel.moveTask(before, target)
            runCurrent()
            val after = fixture.tasks.value.single()
            assertEquals(target, after.effectiveStatus)
            assertEquals(target == TaskStatus.DONE, after.isCompleted)
            assertEquals(1, viewModel.uiState.value.count(target))
            assertEquals(1, viewModel.uiState.value.columns.values.sumOf { it.size })
            coVerify(exactly = 1) { fixture.projectRepository.updateTask(before.movedTo(target)) }
        }
    }

    @Test
    fun `moving to current status does not write to repository`() = runTest {
        val viewModel = board()
        viewModel.moveTask(task(), TaskStatus.TODO)
        runCurrent()
        coVerify(exactly = 0) { fixture.projectRepository.updateTask(any()) }
    }

    @Test
    fun `completion percentage uses story points rather than task count and ignores orphan tasks`() = runTest {
        fixture.projects.value = listOf(project())
        fixture.tasks.value = listOf(task(1, completed = true, points = 2), task(2, points = 6),
            task(3, 999, completed = true, points = 100))
        val viewModel = board()
        val state = viewModel.uiState.value
        assertEquals(2, state.totalTasks)
        assertEquals(8, state.totalPoints)
        assertEquals(2, state.donePoints)
        assertEquals(0.25f, state.velocity, 0f)
        viewModel.moveTask(fixture.tasks.value[1], TaskStatus.DONE)
        runCurrent()
        assertEquals(1f, viewModel.uiState.value.velocity, 0f)
    }

    @Test
    fun `zero story points never divide by zero`() = runTest {
        fixture.projects.value = listOf(project())
        fixture.tasks.value = listOf(task(completed = true, points = 0))
        val viewModel = board()
        assertEquals(0f, viewModel.uiState.value.velocity, 0f)
    }

    @Test
    fun `project filter scopes completion but search only hides cards`() = runTest {
        fixture.projects.value = listOf(project(1), project(2))
        fixture.tasks.value = listOf(task(1, completed = true), task(2), task(3, 2))
        val viewModel = board()
        viewModel.selectProject(1)
        viewModel.setQuery("  TASK 1 ")
        runCurrent()
        val state = viewModel.uiState.value
        assertEquals(1L, state.selectedProjectId)
        assertEquals(2, state.totalTasks)
        assertEquals(0.5f, state.velocity, 0f)
        assertEquals(listOf(1L), state.columns.values.flatten().map { it.task.id })
        viewModel.setQuery("no match")
        runCurrent()
        assertTrue(viewModel.uiState.value.columns.values.all { it.isEmpty() })
        assertEquals(0.5f, viewModel.uiState.value.velocity, 0f)
    }

    @Test
    fun `deleting selected project restores all projects and drops orphan tasks`() = runTest {
        fixture.projects.value = listOf(project(1), project(2))
        fixture.tasks.value = listOf(task(1), task(2, 2))
        val viewModel = board()
        viewModel.selectProject(1)
        runCurrent()
        fixture.projects.value = listOf(project(2))
        runCurrent()
        assertNull(viewModel.uiState.value.selectedProjectId)
        assertEquals(listOf(2L), viewModel.uiState.value.columns.values.flatten().map { it.task.id })
    }

    @Test
    fun `legacy completion flag takes precedence over stored status`() {
        assertEquals(TaskStatus.DONE, task(completed = true).copy(status = TaskStatus.REVIEW).effectiveStatus)
        assertEquals(TaskStatus.TODO, task().copy(status = TaskStatus.DONE).effectiveStatus)
        assertNull(TaskStatus.DONE.next)
        assertEquals(TaskStatus.IN_PROGRESS, TaskStatus.TODO.next)
    }
}
