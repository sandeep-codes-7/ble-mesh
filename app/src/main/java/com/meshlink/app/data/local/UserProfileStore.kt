package com.meshlink.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.meshlink.app.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.profileDataStore by preferencesDataStore(name = "sos_user_profile")

class UserProfileStore(private val context: Context) {

    private object Keys {
        val NODE_ID = stringPreferencesKey("node_id")
        val USERNAME = stringPreferencesKey("username")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val LOCATION_UPDATED_AT = longPreferencesKey("location_updated_at")
    }

    val profileFlow: Flow<UserProfile> = context.profileDataStore.data.map { prefs ->
        val existingNodeId = prefs[Keys.NODE_ID]
        val nodeId = existingNodeId ?: UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
        UserProfile(
            nodeId = nodeId,
            username = prefs[Keys.USERNAME].orEmpty(),
            latitude = prefs[Keys.LATITUDE],
            longitude = prefs[Keys.LONGITUDE],
            locationUpdatedAtMs = prefs[Keys.LOCATION_UPDATED_AT]
        )
    }

    suspend fun ensureNodeId(): String {
        var resolved = ""
        context.profileDataStore.edit { prefs ->
            val current = prefs[Keys.NODE_ID]
            if (current != null) {
                resolved = current
            } else {
                resolved = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
                prefs[Keys.NODE_ID] = resolved
            }
        }
        return resolved
    }

    suspend fun saveProfile(username: String, latitude: Double?, longitude: Double?) {
        context.profileDataStore.edit { prefs ->
            if (prefs[Keys.NODE_ID] == null) {
                prefs[Keys.NODE_ID] = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
            }
            prefs[Keys.USERNAME] = username
            if (latitude != null && longitude != null) {
                prefs[Keys.LATITUDE] = latitude
                prefs[Keys.LONGITUDE] = longitude
                prefs[Keys.LOCATION_UPDATED_AT] = System.currentTimeMillis()
            } else {
                prefs.remove(Keys.LATITUDE)
                prefs.remove(Keys.LONGITUDE)
            }
        }
    }

    suspend fun updateCoordinates(latitude: Double, longitude: Double) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.LATITUDE] = latitude
            prefs[Keys.LONGITUDE] = longitude
            prefs[Keys.LOCATION_UPDATED_AT] = System.currentTimeMillis()
        }
    }
}
