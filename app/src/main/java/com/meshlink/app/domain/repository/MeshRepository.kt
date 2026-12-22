package com.meshlink.app.domain.repository

import com.meshlink.app.domain.model.MeshDiagnostics
import com.meshlink.app.domain.model.MeshEngineState
import com.meshlink.app.domain.model.PeerNode
import com.meshlink.app.domain.model.SosMessage
import com.meshlink.app.domain.model.UserProfile
import kotlinx.coroutines.flow.StateFlow

/**
 * Contract between the SOS Compose UI and the Offline-First + BLE Mesh Core.
 */
interface MeshRepository {
    val userProfile: StateFlow<UserProfile>
    val isProfileLoaded: StateFlow<Boolean>
    val engineState: StateFlow<MeshEngineState>
    val messages: StateFlow<List<SosMessage>>
    val peers: StateFlow<List<PeerNode>>
    val diagnostics: StateFlow<MeshDiagnostics>

    suspend fun saveProfile(username: String, latitude: Double?, longitude: Double?)
    suspend fun updateCoordinates(latitude: Double, longitude: Double)
    suspend fun sendMessage(body: String, isSosAlert: Boolean = false)

    fun startMesh()
    fun stopMesh()
}
