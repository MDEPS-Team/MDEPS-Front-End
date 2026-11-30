package com.example.mdeps_application.iam.application

import com.example.mdeps_application.R
import com.example.mdeps_application.iam.domain.*
import com.example.mdeps_application.testing.ViewModelTest
import io.mockk.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegistrationViewModelTest : ViewModelTest() {
    private val repository = mockk<AuthRepository>()
    private val validDraft = RegistrationDraft(
        firstName = "Alex", lastName = "Rivera", birthDay = "15", birthMonth = "6", birthYear = "1995",
        email = "alex@example.com", phone = "987654321", password = "Valid123!",
        confirmPassword = "Valid123!", acceptedTerms = true, position = "Engineer", specialty = "Mobile",
        experience = ExperienceRange.Y4_7, role = PmoRole.PROJECT_LEADER,
    )

    private fun contactForm(): RegistrationViewModel = track(RegistrationViewModel(repository)).also {
        it.update { validDraft }
        it.next()
        assertEquals(RegistrationStep.CONTACT, it.uiState.value.step)
    }

    @Test
    fun `empty personal form remains on first step with required errors`() {
        val viewModel = track(RegistrationViewModel(repository))
        viewModel.next()
        assertEquals(RegistrationStep.PERSONAL, viewModel.uiState.value.step)
        assertEquals(setOf(RegistrationField.FIRST_NAME, RegistrationField.LAST_NAME, RegistrationField.BIRTH_DATE),
            viewModel.uiState.value.errors.keys)
        coVerify(exactly = 0) { repository.register(any()) }
    }

    @Test
    fun `empty email prevents advancing and is cleared after correction`() {
        val viewModel = contactForm()
        viewModel.update { it.copy(email = "   ") }
        viewModel.next()
        assertEquals(mapOf(RegistrationField.EMAIL to R.string.reg_error_email), viewModel.uiState.value.errors)
        assertEquals(RegistrationStep.CONTACT, viewModel.uiState.value.step)
        coVerify(exactly = 0) { repository.register(any()) }
        viewModel.update { it.copy(email = validDraft.email) }
        assertTrue(viewModel.uiState.value.errors.isEmpty())
        viewModel.next()
        assertEquals(RegistrationStep.PROFESSION, viewModel.uiState.value.step)
    }

    @Test
    fun `short password is rejected even with mixed characters`() {
        val viewModel = contactForm()
        viewModel.update { it.copy(password = "Ab1!", confirmPassword = "Ab1!") }
        viewModel.next()
        assertEquals(mapOf(RegistrationField.PASSWORD to R.string.reg_error_password_weak), viewModel.uiState.value.errors)
        assertEquals(RegistrationStep.CONTACT, viewModel.uiState.value.step)
        coVerify(exactly = 0) { repository.register(any()) }
    }

    @Test
    fun `contact errors identify mismatched password phone and unaccepted terms`() {
        val viewModel = contactForm()
        viewModel.update { it.copy(phone = "123", confirmPassword = "different", acceptedTerms = false) }
        viewModel.next()
        assertEquals(setOf(RegistrationField.PHONE, RegistrationField.CONFIRM_PASSWORD, RegistrationField.TERMS),
            viewModel.uiState.value.errors.keys)
    }

    @Test
    fun `submission stays loading until success saves profile and ignores duplicate submit`() = runTest {
        val user = User("1", validDraft.email, validDraft.fullName, "PROJECT_LEADER", null)
        val response = CompletableDeferred<Result<User>>()
        coEvery { repository.register(validDraft) } coAnswers { response.await() }
        coEvery { repository.saveUserProfile(user) } just Runs
        val viewModel = contactForm()
        viewModel.next()
        viewModel.next()
        viewModel.next()
        runCurrent()
        assertTrue(viewModel.uiState.value.isSubmitting)
        assertEquals(RegistrationStep.ROLE, viewModel.uiState.value.step)
        viewModel.next()
        runCurrent()
        coVerify(exactly = 1) { repository.register(validDraft) }
        response.complete(Result.success(user))
        runCurrent()
        assertFalse(viewModel.uiState.value.isSubmitting)
        assertEquals(RegistrationStep.DONE, viewModel.uiState.value.step)
        assertEquals(user, viewModel.uiState.value.registeredUser)
        coVerify(exactly = 1) { repository.saveUserProfile(user) }
    }

    @Test
    fun `failed submission stops loading and allows retry`() = runTest {
        coEvery { repository.register(any()) } returns Result.failure(IllegalStateException("Offline"))
        val viewModel = contactForm()
        repeat(3) { viewModel.next() }
        runCurrent()
        assertEquals(RegistrationStep.ROLE, viewModel.uiState.value.step)
        assertFalse(viewModel.uiState.value.isSubmitting)
        assertEquals(R.string.reg_error_submit, viewModel.uiState.value.submitErrorRes)
        assertNull(viewModel.uiState.value.registeredUser)
        coVerify(exactly = 0) { repository.saveUserProfile(any()) }
        viewModel.clearSubmitError()
        assertNull(viewModel.uiState.value.submitErrorRes)
        viewModel.next()
        runCurrent()
        coVerify(exactly = 2) { repository.register(validDraft) }
    }

    @Test
    fun `email and password policies reject blanks malformed addresses and short passwords`() {
        listOf("", " ", "alex", "alex@", "@example.com").forEach { assertFalse(EmailPolicy.isValid(it)) }
        assertTrue(EmailPolicy.isValid(" alex+mobile@example.com "))
        listOf("", "Ab1!", "Abcde1!", "abcdefgh").forEach { assertFalse(PasswordPolicy.isAcceptable(it)) }
        assertTrue(PasswordPolicy.isAcceptable("Abcdef1!"))
        assertEquals(PasswordStrength.NONE, PasswordPolicy.strength(""))
    }
}
