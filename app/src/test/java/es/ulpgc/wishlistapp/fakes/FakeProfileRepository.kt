package es.ulpgc.wishlistapp.fakes

import es.ulpgc.wishlistapp.domain.model.EditableProfile
import es.ulpgc.wishlistapp.domain.model.UserProfile
import es.ulpgc.wishlistapp.domain.repository.ProfileRepository

class FakeProfileRepository : ProfileRepository {
    var loadOwnProfileResult: Result<UserProfile> =
        Result.failure(UnsupportedOperationException("loadOwnProfile result not configured"))
    var loadFriendProfileResult: Result<UserProfile> =
        Result.failure(UnsupportedOperationException("loadFriendProfile result not configured"))
    var updateOwnProfileResult: Result<Unit> =
        Result.failure(UnsupportedOperationException("updateOwnProfile result not configured"))
    var regenerateFriendCodeResult: Result<String> =
        Result.failure(UnsupportedOperationException("regenerateFriendCode result not configured"))

    var loadOwnProfileCallCount = 0
        private set
    var regenerateFriendCodeCallCount = 0
        private set
    val updatedProfiles = mutableListOf<EditableProfile>()
    val updateOwnProfileCallCount: Int
        get() = updatedProfiles.size

    override suspend fun loadOwnProfile(): Result<UserProfile> {
        loadOwnProfileCallCount++
        return loadOwnProfileResult
    }

    override suspend fun loadFriendProfile(friendUid: String): Result<UserProfile> =
        loadFriendProfileResult

    override suspend fun updateOwnProfile(profile: EditableProfile): Result<Unit> {
        updatedProfiles += profile
        return updateOwnProfileResult
    }

    override suspend fun regenerateFriendCode(): Result<String> {
        regenerateFriendCodeCallCount++
        return regenerateFriendCodeResult
    }
}
