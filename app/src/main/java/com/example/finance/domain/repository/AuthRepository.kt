package com.example.finance.domain.repository

import com.example.finance.data.remote.GroupPublicDto

interface AuthRepository {
    suspend fun loginWithGoogle(idToken: String)
    suspend fun listGroups(): List<GroupPublicDto>
    suspend fun resolveCurrentUserId(): String?
    suspend fun setSelectedGroup(groupId: String)
    suspend fun logout()
}

