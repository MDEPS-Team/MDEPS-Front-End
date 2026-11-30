package com.example.mdeps_application.pm.application

import com.example.mdeps_application.iam.domain.AuthRepository
import com.example.mdeps_application.pm.data.RemoteProfileSyncRepository
import com.example.mdeps_application.pm.data.UserSettingsSyncRepository
import com.example.mdeps_application.pm.domain.*
import com.example.mdeps_application.testing.PortfolioFixture
import com.example.mdeps_application.testing.ViewModelTest
import io.mockk.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest : ViewModelTest() {
    private val fixture = PortfolioFixture()
    private val initial = ProfileOperationalPrefs(passwordLastUpdatedAt = 1_700_000_000_000L)
    private val preferences = MutableStateFlow(initial)
    private val authRepository = mockk<AuthRepository> {
        every { observeUserProfile() } returns flowOf(null)
        every { getToken() } returns flowOf(null)
    }
    private val profileRepository = mockk<ProfileRepository> {
        every { observeOperationalPrefs() } returns preferences
    }
    private val remoteProfileRepository = mockk<RemoteProfileSyncRepository>()
    private val settingsRepository = mockk<UserSettingsSyncRepository> {
        coEvery { syncFromRemote() } returns Result.success(initial)
        coEvery { saveAndSync(any()) } coAnswers {
            preferences.value = firstArg()
            Result.success(Unit)
        }
    }

    private fun viewModel() = track(ProfileViewModel(authRepository, profileRepository, fixture.projectRepository,
        fixture.riskRepository, fixture.milestoneRepository, fixture.preferencesStore,
        remoteProfileRepository, settingsRepository))

    @Test
    fun `initial preferences come from repository`() = runTest {
        preferences.value = initial.copy(timezoneKey = "utc_minus_5", languageTag = "es", darkStudioTheme = true)
        val viewModel = viewModel()
        runCurrent()
        assertEquals(preferences.value, viewModel.uiState.value.operational)
        coVerify(exactly = 1) { settingsRepository.syncFromRemote() }
        coVerify(exactly = 0) { settingsRepository.saveAndSync(any()) }
    }

    @Test
    fun `timezone updates immediately and persists without changing other preferences`() = runTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.setTimezone("utc_minus_5")
        val expected = initial.copy(timezoneKey = "utc_minus_5")
        assertEquals(expected, viewModel.uiState.value.operational)
        runCurrent()
        coVerify(exactly = 1) { settingsRepository.saveAndSync(expected) }
        assertEquals(expected, preferences.value)
    }

    @Test
    fun `methodology update preserves timezone and other preferences`() = runTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.setMethodology(ProfileMethodology.WATERFALL)
        val expected = initial.copy(methodology = ProfileMethodology.WATERFALL)
        assertEquals(expected, viewModel.uiState.value.operational)
        runCurrent()
        coVerify(exactly = 1) { settingsRepository.saveAndSync(expected) }
    }

    @Test
    fun `digest frequency update preserves other preferences`() = runTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.setDigest(ProfileDigestFrequency.WEEKLY)
        val expected = initial.copy(digest = ProfileDigestFrequency.WEEKLY)
        assertEquals(expected, viewModel.uiState.value.operational)
        runCurrent()
        coVerify(exactly = 1) { settingsRepository.saveAndSync(expected) }
    }

    @Test
    fun `dark studio can be enabled and disabled and each state is persisted`() = runTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.setDarkStudio(true)
        assertEquals(initial.copy(darkStudioTheme = true), viewModel.uiState.value.operational)
        runCurrent()
        viewModel.setDarkStudio(false)
        runCurrent()
        assertEquals(initial, viewModel.uiState.value.operational)
        coVerifySequence {
            settingsRepository.syncFromRemote()
            settingsRepository.saveAndSync(initial.copy(darkStudioTheme = true))
            settingsRepository.saveAndSync(initial)
        }
    }

    @Test
    fun `language update persists and retains previous preference changes`() = runTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.setTimezone("utc_minus_5")
        runCurrent()
        viewModel.setLanguage("es")
        val expected = initial.copy(timezoneKey = "utc_minus_5", languageTag = "es")
        assertEquals(expected, viewModel.uiState.value.operational)
        runCurrent()
        assertEquals(expected, preferences.value)
        coVerify(exactly = 1) { settingsRepository.saveAndSync(expected) }
    }

    @Test
    fun `repository emissions update operational state`() = runTest {
        val viewModel = viewModel()
        runCurrent()
        val updated = initial.copy(languageTag = "es", digest = ProfileDigestFrequency.WEEKLY)
        preferences.value = updated
        runCurrent()
        assertEquals(updated, viewModel.uiState.value.operational)
        coVerify(exactly = 0) { settingsRepository.saveAndSync(any()) }
    }
}
