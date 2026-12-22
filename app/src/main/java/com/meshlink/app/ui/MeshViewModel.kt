package com.meshlink.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.meshlink.app.domain.model.MeshDiagnostics
import com.meshlink.app.domain.model.MeshEngineState
import com.meshlink.app.domain.model.PeerNode
import com.meshlink.app.domain.model.SosMessage
import com.meshlink.app.domain.model.UserProfile
import com.meshlink.app.domain.repository.MeshRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MeshViewModel(
    private val repository: MeshRepository
) : ViewModel() {

    val userProfile: StateFlow<UserProfile> = repository.userProfile
    val isProfileLoaded: StateFlow<Boolean> = repository.isProfileLoaded
    val engineState: StateFlow<MeshEngineState> = repository.engineState
    val messages: StateFlow<List<SosMessage>> = repository.messages
    val peers: StateFlow<List<PeerNode>> = repository.peers
    val diagnostics: StateFlow<MeshDiagnostics> = repository.diagnostics

    fun toggleMesh() {
        when (engineState.value) {
            MeshEngineState.ACTIVE, MeshEngineState.STARTING -> repository.stopMesh()
            else -> repository.startMesh()
        }
    }

    fun startMesh() = repository.startMesh()

    fun saveProfile(username: String, latitude: Double?, longitude: Double?) {
        val cleaned = username.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            repository.saveProfile(cleaned, latitude, longitude)
        }
    }

    fun sendMessage(body: String) {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.sendMessage(trimmed, isSosAlert = false)
        }
    }

    fun sendSosBeacon() {
        val profile = userProfile.value
        val beaconText = "SOS! Need assistance. Coordinates: ${profile.formattedCoordinates()}"
        viewModelScope.launch {
            repository.sendMessage(beaconText, isSosAlert = true)
        }
    }

    class Factory(private val repository: MeshRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MeshViewModel(repository) as T
        }
    }
}
