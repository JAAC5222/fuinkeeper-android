package com.example.finance.data.remote

import com.example.finance.data.preferences.AppPreferences
import dagger.Lazy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On a 401, trades the refresh token for a new token pair and retries once.
 * The server rotates refresh tokens and treats reuse as theft, so only one
 * refresh may run at a time.
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val appPreferences: AppPreferences,
    private val api: Lazy<FuinKeeperApi>
) : Authenticator {

    @Synchronized
    override fun authenticate(route: Route?, response: Response): Request? {
        val request = response.request
        val path = request.url.encodedPath
        if (UNAUTHENTICATED_PATHS.any { path.endsWith(it) }) return null
        if (response.priorResponse != null) return null

        return runBlocking {
            val current = appPreferences.jwtToken.first() ?: return@runBlocking null

            // Another request already refreshed while this one was waiting
            if (request.header("Authorization") != "Bearer $current") {
                return@runBlocking request.withToken(current)
            }

            val refreshToken = appPreferences.refreshToken.first()
            if (refreshToken == null) {
                appPreferences.clearAuthSession()
                return@runBlocking null
            }

            val result = try {
                api.get().refresh(RefreshTokenDto(refreshToken)).execute()
            } catch (_: IOException) {
                return@runBlocking null // offline: keep the session
            }

            val tokens = result.body()
            if (result.isSuccessful && tokens != null) {
                appPreferences.setTokens(tokens.access_token, tokens.refresh_token)
                request.withToken(tokens.access_token)
            } else {
                // Expired, revoked, or the email was removed from the allowlist
                if (result.code() == 401 || result.code() == 403) {
                    appPreferences.clearAuthSession()
                }
                null
            }
        }
    }

    private fun Request.withToken(token: String): Request =
        newBuilder().header("Authorization", "Bearer $token").build()

    private companion object {
        val UNAUTHENTICATED_PATHS = listOf("/auth/google", "/auth/refresh", "/auth/logout")
    }
}
