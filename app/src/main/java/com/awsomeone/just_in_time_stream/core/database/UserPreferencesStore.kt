package com.awsomeone.just_in_time_stream.core.database

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.awsomeone.just_in_time_stream.core.model.PerformanceOverride
import com.awsomeone.just_in_time_stream.model.AutoDeletePolicy
import com.awsomeone.just_in_time_stream.model.NetworkRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "stardusty_prefs")

data class UserPreferences(
    val preferredServerId: String = "vidqueen_auto",
    val selectedStorageId: String = "internal",
    val smartNextEpisode: Boolean = true,
    val autoDeletePolicy: AutoDeletePolicy = AutoDeletePolicy.AFTER_24H,
    val networkRule: NetworkRule = NetworkRule.WIFI_AND_ETHERNET,
    val performanceOverride: PerformanceOverride = PerformanceOverride.AUTO,
    val audioBoost: Float = 2.2f,
    val subtitleScale: String = "Medium",
    val selectedMarketCode: String = "GLOBAL"
)

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val PREFERRED_SERVER = stringPreferencesKey("preferred_server")
        val STORAGE_ID = stringPreferencesKey("storage_id")
        val SMART_NEXT_EP = booleanPreferencesKey("smart_next_ep")
        val AUTO_DELETE = stringPreferencesKey("auto_delete")
        val NETWORK_RULE = stringPreferencesKey("network_rule")
        val PERF_OVERRIDE = stringPreferencesKey("perf_override")
        val AUDIO_BOOST = floatPreferencesKey("audio_boost")
        val SUB_SCALE = stringPreferencesKey("sub_scale")
        val SELECTED_MARKET = stringPreferencesKey("selected_market")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            preferredServerId = prefs[Keys.PREFERRED_SERVER] ?: "vidqueen_auto",
            selectedStorageId = prefs[Keys.STORAGE_ID] ?: "internal",
            smartNextEpisode = prefs[Keys.SMART_NEXT_EP] ?: true,
            autoDeletePolicy = runCatching {
                AutoDeletePolicy.valueOf(prefs[Keys.AUTO_DELETE] ?: AutoDeletePolicy.AFTER_24H.name)
            }.getOrDefault(AutoDeletePolicy.AFTER_24H),
            networkRule = runCatching {
                NetworkRule.valueOf(prefs[Keys.NETWORK_RULE] ?: NetworkRule.WIFI_AND_ETHERNET.name)
            }.getOrDefault(NetworkRule.WIFI_AND_ETHERNET),
            performanceOverride = runCatching {
                PerformanceOverride.valueOf(prefs[Keys.PERF_OVERRIDE] ?: PerformanceOverride.AUTO.name)
            }.getOrDefault(PerformanceOverride.AUTO),
            audioBoost = prefs[Keys.AUDIO_BOOST] ?: 2.2f,
            subtitleScale = prefs[Keys.SUB_SCALE] ?: "Medium",
            selectedMarketCode = prefs[Keys.SELECTED_MARKET] ?: "GLOBAL"
        )
    }

    suspend fun setPreferredServer(serverId: String) {
        context.dataStore.edit { it[Keys.PREFERRED_SERVER] = serverId }
    }

    suspend fun setSelectedStorage(storageId: String) {
        context.dataStore.edit { it[Keys.STORAGE_ID] = storageId }
    }

    suspend fun setSmartNextEpisode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SMART_NEXT_EP] = enabled }
    }

    suspend fun setAutoDeletePolicy(policy: AutoDeletePolicy) {
        context.dataStore.edit { it[Keys.AUTO_DELETE] = policy.name }
    }

    suspend fun setNetworkRule(rule: NetworkRule) {
        context.dataStore.edit { it[Keys.NETWORK_RULE] = rule.name }
    }

    suspend fun setPerformanceOverride(override: PerformanceOverride) {
        context.dataStore.edit { it[Keys.PERF_OVERRIDE] = override.name }
    }

    suspend fun setAudioBoost(boost: Float) {
        context.dataStore.edit { it[Keys.AUDIO_BOOST] = boost }
    }

    suspend fun setSubtitleScale(scale: String) {
        context.dataStore.edit { it[Keys.SUB_SCALE] = scale }
    }

    suspend fun setSelectedMarketCode(code: String) {
        context.dataStore.edit { it[Keys.SELECTED_MARKET] = code }
    }
}
