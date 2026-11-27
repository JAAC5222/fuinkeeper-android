package com.example.finance.data.repository

import com.example.finance.data.preferences.AppPreferences
import com.example.finance.data.remote.FuinKeeperApi
import com.example.finance.data.remote.GoogleLoginDto
import com.example.finance.data.remote.GroupPublicDto
import com.example.finance.data.remote.RefreshTokenDto
import com.example.finance.domain.repository.AuthRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val api: FuinKeeperApi,
    private val appPreferences: AppPreferences
) : AuthRepository {

    override suspend fun loginWithGoogle(idToken: String) {
        val tokens = api.googleLogin(GoogleLoginDto(idToken))
        appPreferences.setTokens(tokens.access_token, tokens.refresh_token)
        val user = api.me()
        appPreferences.setUserId(user.id)
        appPreferences.setProfileName(user.name)
    }

    override suspend fun listGroups(): List<GroupPublicDto> =
        runCatching { api.listGroups() }.getOrElse { emptyList() }

    override suspend fun resolveCurrentUserId(): String? {
        val persisted = appPreferences.userId.first()
        if (!persisted.isNullOrBlank()) return persisted

        return runCatching { api.me().id }
            .getOrNull()
            ?.also { appPreferences.setUserId(it) }
    }

    override suspend fun setSelectedGroup(groupId: String) {
        appPreferences.setSelectedGroupId(groupId)
    }

    override suspend fun logout() {
        appPreferences.refreshToken.first()?.let { token ->
            runCatching { api.logout(RefreshTokenDto(token)) }
        }
        appPreferences.clearAuthSession()
    }
}

