package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.Branch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.endpointDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "branch_endpoint_preferences"
)

class EndpointPreferences(private val context: Context) {

    private fun keyFor(branch: Branch): Preferences.Key<String> =
        stringPreferencesKey("endpoint_url_${branch.name.lowercase()}")

    val endpointUrlsFlow: Flow<Map<Branch, String>> = context.endpointDataStore.data.map { prefs ->
        Branch.entries.associateWith { branch ->
            val stored = prefs[keyFor(branch)]?.trim()
            if (!stored.isNullOrEmpty() && isValidEndpointUrl(stored)) {
                stored
            } else {
                branch.defaultEndpointUrl
            }
        }
    }

    suspend fun getEndpointUrl(branch: Branch): String {
        val prefs = context.endpointDataStore.data.first()
        val stored = prefs[keyFor(branch)]?.trim()
        return if (!stored.isNullOrEmpty() && isValidEndpointUrl(stored)) {
            stored
        } else {
            branch.defaultEndpointUrl
        }
    }

    suspend fun saveEndpoints(overrides: Map<Branch, String>) {
        context.endpointDataStore.edit { prefs ->
            overrides.forEach { (branch, rawUrl) ->
                val cleaned = rawUrl.trim()
                if (cleaned.isEmpty() || cleaned == branch.defaultEndpointUrl) {
                    prefs.remove(keyFor(branch))
                } else if (isValidEndpointUrl(cleaned)) {
                    prefs[keyFor(branch)] = cleaned
                }
            }
        }
    }

    suspend fun resetToDefaults() {
        context.endpointDataStore.edit { prefs ->
            Branch.entries.forEach { branch ->
                prefs.remove(keyFor(branch))
            }
        }
    }

    companion object {
        fun isValidEndpointUrl(url: String): Boolean {
            val trimmed = url.trim()
            return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > 12
        }
    }
}
