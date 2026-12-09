package es.ulpgc.wishlistapp.ui.screens.profile.own

import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.error.UsernameAlreadyTakenException
import es.ulpgc.wishlistapp.domain.model.EditableProfile
import es.ulpgc.wishlistapp.domain.model.UserProfile
import es.ulpgc.wishlistapp.fakes.FakeProfileRepository
import es.ulpgc.wishlistapp.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val profile = UserProfile(
        uid = "user-1",
        username = "alicia",
        name = "Alicia",
        friendCode = "ABC12345",
        description = "Descripción original",
        hobbies = listOf("Lectura"),
        avatarId = "avatar-1",
        shirtSize = "M",
        pantsSize = "S",
        shoeSize = "38"
    )

    @Test
    fun loadsProfileWhenViewModelIsCreated() = runTest(mainDispatcherRule.testDispatcher) {
        val repository = FakeProfileRepository().apply {
            loadOwnProfileResult = Result.success(profile)
        }
        val viewModel = ProfileViewModel(repository)

        advanceUntilIdle()

        assertEquals(profile, viewModel.state.value.profile)
        assertFalse(viewModel.state.value.isLoading)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun showsNoInternetMessageWhenLoadingFailsWithoutConnection() =
        runTest(mainDispatcherRule.testDispatcher) {
            val exception = NoInternetException()
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.failure(exception)
            }
            val viewModel = ProfileViewModel(repository)

            advanceUntilIdle()

            assertEquals(exception.message, viewModel.state.value.error)
            assertFalse(viewModel.state.value.isLoading)
        }

    @Test
    fun showsFallbackWhenLoadingFailsWithNonDomainException() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.failure(IllegalStateException("internal error"))
            }
            val viewModel = ProfileViewModel(repository)

            advanceUntilIdle()

            assertEquals("No se pudo cargar el perfil.", viewModel.state.value.error)
            assertFalse(viewModel.state.value.isLoading)
        }

    @Test
    fun retryLoadingLoadsProfileAfterPreviousFailure() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.failure(IllegalStateException("initial error"))
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()
            repository.loadOwnProfileResult = Result.success(profile)

            viewModel.onEvent(ProfileEvent.RetryLoading)
            advanceUntilIdle()

            assertEquals(2, repository.loadOwnProfileCallCount)
            assertEquals(profile, viewModel.state.value.profile)
            assertFalse(viewModel.state.value.isLoading)
            assertNull(viewModel.state.value.error)
        }

    @Test
    fun startEditingCopiesProfileIntoDraft() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = createLoadedViewModel()

            viewModel.onEvent(ProfileEvent.StartEditing)

            assertEquals(profile.toEditableProfile(), viewModel.state.value.draft)
            assertTrue(viewModel.state.value.isEditing)
        }

    @Test
    fun startEditingWithoutLoadedProfileDoesNotChangeState() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.failure(IllegalStateException("load failed"))
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()
            val stateBefore = viewModel.state.value

            viewModel.onEvent(ProfileEvent.StartEditing)

            assertEquals(stateBefore, viewModel.state.value)
        }

    @Test
    fun fieldEventsUpdateEditingDraft() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = createLoadedViewModel()
            viewModel.onEvent(ProfileEvent.StartEditing)

            viewModel.onEvent(ProfileEvent.NameChanged("Beatriz"))
            viewModel.onEvent(ProfileEvent.UsernameChanged("bea_123"))
            viewModel.onEvent(ProfileEvent.DescriptionChanged("Nueva descripción"))
            viewModel.onEvent(ProfileEvent.ShirtSizeChanged("L"))
            viewModel.onEvent(ProfileEvent.PantsSizeChanged("M"))
            viewModel.onEvent(ProfileEvent.ShoeSizeChanged("40"))
            viewModel.onEvent(ProfileEvent.AvatarChanged("avatar-2"))

            val draft = requireNotNull(viewModel.state.value.draft)
            assertEquals("Beatriz", draft.name)
            assertEquals("bea_123", draft.username)
            assertEquals("Nueva descripción", draft.description)
            assertEquals("L", draft.shirtSize)
            assertEquals("M", draft.pantsSize)
            assertEquals("40", draft.shoeSize)
            assertEquals("avatar-2", draft.avatarId)
        }

    @Test
    fun fieldEventsAreIgnoredWhenNotEditing() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = createLoadedViewModel()
            val stateBefore = viewModel.state.value

            viewModel.onEvent(ProfileEvent.NameChanged("Beatriz"))
            viewModel.onEvent(ProfileEvent.UsernameChanged("bea_123"))
            viewModel.onEvent(ProfileEvent.DescriptionChanged("Nueva descripción"))
            viewModel.onEvent(ProfileEvent.ShirtSizeChanged("L"))
            viewModel.onEvent(ProfileEvent.PantsSizeChanged("M"))
            viewModel.onEvent(ProfileEvent.ShoeSizeChanged("40"))
            viewModel.onEvent(ProfileEvent.AvatarChanged("avatar-2"))

            assertEquals(stateBefore, viewModel.state.value)
        }

    @Test
    fun fieldEventsLimitNameUsernameAndDescriptionLengths() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = createLoadedViewModel()
            viewModel.onEvent(ProfileEvent.StartEditing)

            val usernameInput = "Ana_12345678901234567890_extra"
            val nameInput = "Nombre de perfil con caracteres variados: Alicia Martinez 2026"
            val descriptionInput =
                "Descripción variada del perfil, con palabras y números 12345. ".repeat(5)

            viewModel.onEvent(ProfileEvent.UsernameChanged(usernameInput))
            viewModel.onEvent(ProfileEvent.NameChanged(nameInput))
            viewModel.onEvent(ProfileEvent.DescriptionChanged(descriptionInput))

            val draft = requireNotNull(viewModel.state.value.draft)
            assertEquals(20, draft.username.length)
            assertEquals(usernameInput.take(20), draft.username)
            assertEquals(50, draft.name.length)
            assertEquals(nameInput.take(50), draft.name)
            assertEquals(200, draft.description.length)
            assertEquals(descriptionInput.take(200), draft.description)
        }

    @Test
    fun hobbyToggleAddsAndThenRemovesHobby() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = createLoadedViewModel()
            viewModel.onEvent(ProfileEvent.StartEditing)

            viewModel.onEvent(ProfileEvent.HobbyToggled("Cocina"))
            assertEquals(listOf("Lectura", "Cocina"), viewModel.state.value.draft?.hobbies)

            viewModel.onEvent(ProfileEvent.HobbyToggled("Cocina"))
            assertEquals(listOf("Lectura"), viewModel.state.value.draft?.hobbies)
        }

    @Test
    fun cancelEditingDiscardsDraftAndKeepsOriginalProfile() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = createLoadedViewModel()
            viewModel.onEvent(ProfileEvent.StartEditing)
            viewModel.onEvent(ProfileEvent.NameChanged("Changed"))

            viewModel.onEvent(ProfileEvent.CancelEditing)

            assertEquals(profile, viewModel.state.value.profile)
            assertNull(viewModel.state.value.draft)
            assertFalse(viewModel.state.value.isEditing)
        }

    @Test
    fun saveWithBlankNameSetsNameErrorWithoutCallingRepository() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.success(profile)
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()
            viewModel.onEvent(ProfileEvent.StartEditing)
            viewModel.onEvent(ProfileEvent.NameChanged("   "))

            viewModel.onEvent(ProfileEvent.SaveChanges)

            assertEquals("El nombre es obligatorio.", viewModel.state.value.nameError)
            assertEquals(0, repository.updateOwnProfileCallCount)
        }

    @Test
    fun saveWithBlankUsernameSetsUsernameErrorWithoutCallingRepository() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.success(profile)
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()
            viewModel.onEvent(ProfileEvent.StartEditing)
            viewModel.onEvent(ProfileEvent.UsernameChanged("   "))

            viewModel.onEvent(ProfileEvent.SaveChanges)

            assertEquals("El nombre de usuario es obligatorio.", viewModel.state.value.usernameError)
            assertEquals(0, repository.updateOwnProfileCallCount)
        }

    @Test
    fun saveWithInvalidUsernameSetsFormatErrorWithoutCallingRepository() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.success(profile)
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()
            viewModel.onEvent(ProfileEvent.StartEditing)
            viewModel.onEvent(ProfileEvent.UsernameChanged("a b"))

            viewModel.onEvent(ProfileEvent.SaveChanges)

            assertEquals(
                "Usa entre 3 y 20 letras, números o guiones bajos.",
                viewModel.state.value.usernameError
            )
            assertEquals(0, repository.updateOwnProfileCallCount)
        }

    @Test
    fun successfulSaveTrimsFieldsUpdatesProfileAndLeavesEditing() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.success(profile)
                updateOwnProfileResult = Result.success(Unit)
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()
            viewModel.onEvent(ProfileEvent.StartEditing)
            viewModel.onEvent(ProfileEvent.NameChanged("  Beatriz  "))
            viewModel.onEvent(ProfileEvent.UsernameChanged("  bea_123  "))
            viewModel.onEvent(ProfileEvent.DescriptionChanged("  Nueva descripción  "))

            viewModel.onEvent(ProfileEvent.SaveChanges)
            advanceUntilIdle()

            assertEquals(
                EditableProfile(
                    username = "bea_123",
                    name = "Beatriz",
                    description = "Nueva descripción",
                    hobbies = profile.hobbies,
                    avatarId = profile.avatarId,
                    shirtSize = profile.shirtSize,
                    pantsSize = profile.pantsSize,
                    shoeSize = profile.shoeSize
                ),
                repository.updatedProfiles.single()
            )
            assertEquals("Beatriz", viewModel.state.value.profile?.name)
            assertEquals("bea_123", viewModel.state.value.profile?.username)
            assertEquals("Nueva descripción", viewModel.state.value.profile?.description)
            assertFalse(viewModel.state.value.isEditing)
            assertFalse(viewModel.state.value.isSaving)
        }

    @Test
    fun savingSetsIsSavingBeforeCoroutineCompletes() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = createLoadedViewModel()
            viewModel.onEvent(ProfileEvent.StartEditing)

            viewModel.onEvent(ProfileEvent.SaveChanges)

            assertTrue(viewModel.state.value.isSaving)
            advanceUntilIdle()
            assertFalse(viewModel.state.value.isSaving)
        }

    @Test
    fun usernameAlreadyTakenShowsUsernameErrorAndKeepsEditing() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.success(profile)
                updateOwnProfileResult = Result.failure(UsernameAlreadyTakenException())
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()
            viewModel.onEvent(ProfileEvent.StartEditing)

            viewModel.onEvent(ProfileEvent.SaveChanges)
            advanceUntilIdle()

            assertEquals(UsernameAlreadyTakenException().message, viewModel.state.value.usernameError)
            assertNull(viewModel.state.value.error)
            assertTrue(viewModel.state.value.isEditing)
            assertFalse(viewModel.state.value.isSaving)
        }

    @Test
    fun otherSaveFailureShowsFallbackAndPreservesEditingDraft() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.success(profile)
                updateOwnProfileResult = Result.failure(IllegalStateException("internal error"))
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()
            viewModel.onEvent(ProfileEvent.StartEditing)
            viewModel.onEvent(ProfileEvent.NameChanged("Draft name"))
            val draft = viewModel.state.value.draft

            viewModel.onEvent(ProfileEvent.SaveChanges)
            advanceUntilIdle()

            assertEquals("No se pudo guardar el perfil.", viewModel.state.value.error)
            assertEquals(draft, viewModel.state.value.draft)
            assertTrue(viewModel.state.value.isEditing)
            assertFalse(viewModel.state.value.isSaving)
        }

    @Test
    fun noInternetSaveFailureShowsMessageAndPreservesEditingDraft() =
        runTest(mainDispatcherRule.testDispatcher) {
            val exception = NoInternetException()
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.success(profile)
                updateOwnProfileResult = Result.failure(exception)
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()
            viewModel.onEvent(ProfileEvent.StartEditing)
            viewModel.onEvent(ProfileEvent.NameChanged("Draft name"))
            val draft = viewModel.state.value.draft

            viewModel.onEvent(ProfileEvent.SaveChanges)
            advanceUntilIdle()

            assertEquals(exception.message, viewModel.state.value.error)
            assertNotEquals("No se pudo guardar el perfil.", viewModel.state.value.error)
            assertEquals(draft, viewModel.state.value.draft)
            assertTrue(viewModel.state.value.isEditing)
            assertFalse(viewModel.state.value.isSaving)
        }

    @Test
    fun regenerateFriendCodeUpdatesProfile() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.success(profile)
                regenerateFriendCodeResult = Result.success("XYZ98765")
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()

            viewModel.onEvent(ProfileEvent.RegenerateFriendCode)
            advanceUntilIdle()

            assertEquals("XYZ98765", viewModel.state.value.profile?.friendCode)
            assertFalse(viewModel.state.value.isRegeneratingFriendCode)
        }

    @Test
    fun regenerateFriendCodeFailureShowsMessageAndResetsLoadingFlag() =
        runTest(mainDispatcherRule.testDispatcher) {
            val exception = NoInternetException()
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.success(profile)
                regenerateFriendCodeResult = Result.failure(exception)
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()

            viewModel.onEvent(ProfileEvent.RegenerateFriendCode)
            advanceUntilIdle()

            assertEquals(exception.message, viewModel.state.value.error)
            assertFalse(viewModel.state.value.isRegeneratingFriendCode)
        }

    @Test
    fun regenerateFriendCodeDoesNothingWhileEditing() =
        runTest(mainDispatcherRule.testDispatcher) {
            val repository = FakeProfileRepository().apply {
                loadOwnProfileResult = Result.success(profile)
            }
            val viewModel = ProfileViewModel(repository)
            advanceUntilIdle()
            viewModel.onEvent(ProfileEvent.StartEditing)

            viewModel.onEvent(ProfileEvent.RegenerateFriendCode)
            advanceUntilIdle()

            assertEquals(0, repository.regenerateFriendCodeCallCount)
            assertFalse(viewModel.state.value.isRegeneratingFriendCode)
            assertEquals("ABC12345", viewModel.state.value.profile?.friendCode)
        }

    private suspend fun TestScope.createLoadedViewModel(): ProfileViewModel {
        val repository = FakeProfileRepository().apply {
            loadOwnProfileResult = Result.success(profile)
        }
        return ProfileViewModel(repository).also {
            advanceUntilIdle()
        }
    }

    private fun UserProfile.toEditableProfile() = EditableProfile(
        username = username,
        name = name,
        description = description,
        hobbies = hobbies,
        avatarId = avatarId,
        shirtSize = shirtSize,
        pantsSize = pantsSize,
        shoeSize = shoeSize
    )
}
