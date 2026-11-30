package com.example.mdeps_application.iam.application

import com.example.mdeps_application.iam.domain.AuthRepository
import com.example.mdeps_application.iam.domain.Credentials
import com.example.mdeps_application.iam.domain.User
import com.example.mdeps_application.testing.ViewModelTest
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IamViewModelTest : ViewModelTest() {
    private val user = User("1", "alex@example.com", "Alex", "PROJECT_LEADER", null)
    private val repository = mockk<AuthRepository> {
        every { observeUserProfile() } returns flowOf(null)
    }

    @Test
    fun `initial state is idle and unauthenticated`() = runTest {
        val viewModel = track(IamViewModel(repository))
        runCurrent()
        assertEquals(IamUiState(), viewModel.uiState.value)
    }

    @Test
    fun `empty email exposes repository validation error and stops loading`() = runTest {
        // Login delegates validation to AuthRepository; registration validates locally.
        coEvery { repository.login(Credentials("", "Valid123!")) } returns
            Result.failure(IllegalArgumentException("Email is required"))
        val viewModel = track(IamViewModel(repository))
        viewModel.signIn("   ", "Valid123!")
        runCurrent()
        assertEquals("Email is required", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isAuthenticated)
        assertFalse(viewModel.uiState.value.isLoading)
        coVerify(exactly = 1) { repository.login(Credentials("", "Valid123!")) }
    }

    @Test
    fun `short password exposes repository validation error`() = runTest {
        coEvery { repository.login(Credentials(user.email, "Ab1!")) } returns
            Result.failure(IllegalArgumentException("Password is too short"))
        val viewModel = track(IamViewModel(repository))
        viewModel.signIn(user.email, "Ab1!")
        runCurrent()
        assertEquals("Password is too short", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isAuthenticated)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `login stays loading until result and trims only email`() = runTest {
        val response = CompletableDeferred<Result<User>>()
        coEvery { repository.login(any()) } coAnswers { response.await() }
        val viewModel = track(IamViewModel(repository))
        viewModel.signIn("  ${user.email}  ", " Valid123! ")
        runCurrent()
        assertTrue(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.isAuthenticated)
        response.complete(Result.success(user))
        runCurrent()
        assertEquals(IamUiState(isAuthenticated = true, user = user), viewModel.uiState.value)
        coVerify(exactly = 1) { repository.login(Credentials(user.email, " Valid123! ")) }
    }

    @Test
    fun `retry clears previous error while pending and supplies fallback on failure`() = runTest {
        coEvery { repository.login(any()) } returns Result.failure(IllegalStateException("Offline"))
        val viewModel = track(IamViewModel(repository))
        viewModel.signIn(user.email, "Valid123!")
        runCurrent()
        val response = CompletableDeferred<Result<User>>()
        coEvery { repository.login(any()) } coAnswers { response.await() }
        viewModel.signIn(user.email, "Valid123!")
        runCurrent()
        assertTrue(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)
        response.complete(Result.failure(IllegalStateException()))
        runCurrent()
        assertEquals("Sign in failed.", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
        viewModel.clearError()
        assertNull(viewModel.uiState.value.errorMessage)
    }
}
