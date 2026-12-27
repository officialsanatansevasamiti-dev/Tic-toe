package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.royaleDataStore by preferencesDataStore(name = "dg_royale_prefs")

class PreferencesStore(private val context: Context) {
    private val keyDarkMode = booleanPreferencesKey("dark_mode")
    private val keySoundEnabled = booleanPreferencesKey("sound_enabled")
    private val keyMusicEnabled = booleanPreferencesKey("music_enabled")
    private val keyHapticsEnabled = booleanPreferencesKey("haptics_enabled")
    private val keyActiveThemeId = stringPreferencesKey("active_theme_id")
    private val keyLocalPhotoUri = stringPreferencesKey("local_photo_uri")
    private val keyPartnerBonusClaimed = booleanPreferencesKey("partner_bonus_claimed_snakes")
    private val keySmartAlertsEnabled = booleanPreferencesKey("smart_alerts_enabled")
    private val keyLastKnownRank = intPreferencesKey("last_known_rank")
    private val keyLastUsername = stringPreferencesKey("last_username")

    val darkModeFlow: Flow<Boolean> =
        context.royaleDataStore.data.map { it[keyDarkMode] ?: true }

    val soundEnabledFlow: Flow<Boolean> =
        context.royaleDataStore.data.map { it[keySoundEnabled] ?: true }

    val musicEnabledFlow: Flow<Boolean> =
        context.royaleDataStore.data.map { it[keyMusicEnabled] ?: true }

    val hapticsEnabledFlow: Flow<Boolean> =
        context.royaleDataStore.data.map { it[keyHapticsEnabled] ?: true }

    val activeThemeIdFlow: Flow<String> =
        context.royaleDataStore.data.map { it[keyActiveThemeId] ?: BuiltInThemes.defaultTheme.id }

    val localPhotoUriFlow: Flow<String?> =
        context.royaleDataStore.data.map { it[keyLocalPhotoUri] }

    val partnerBonusClaimedFlow: Flow<Boolean> =
        context.royaleDataStore.data.map { it[keyPartnerBonusClaimed] ?: false }

    val smartAlertsEnabledFlow: Flow<Boolean> =
        context.royaleDataStore.data.map { it[keySmartAlertsEnabled] ?: true }

    val lastKnownRankFlow: Flow<Int> =
        context.royaleDataStore.data.map { it[keyLastKnownRank] ?: 0 }

    val lastUsernameFlow: Flow<String> =
        context.royaleDataStore.data.map { it[keyLastUsername] ?: "Champion" }

    suspend fun setDarkMode(enabled: Boolean) {
        context.royaleDataStore.edit { it[keyDarkMode] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.royaleDataStore.edit { it[keySoundEnabled] = enabled }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        context.royaleDataStore.edit { it[keyMusicEnabled] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.royaleDataStore.edit { it[keyHapticsEnabled] = enabled }
    }

    suspend fun setActiveThemeId(id: String) {
        context.royaleDataStore.edit { it[keyActiveThemeId] = id }
    }

    suspend fun setLocalPhotoUri(uri: String?) {
        context.royaleDataStore.edit {
            if (uri.isNullOrBlank()) it.remove(keyLocalPhotoUri) else it[keyLocalPhotoUri] = uri
        }
    }

    suspend fun setPartnerBonusClaimed(claimed: Boolean) {
        context.royaleDataStore.edit { it[keyPartnerBonusClaimed] = claimed }
    }

    suspend fun setSmartAlertsEnabled(enabled: Boolean) {
        context.royaleDataStore.edit { it[keySmartAlertsEnabled] = enabled }
    }

    suspend fun setLastKnownRank(rank: Int) {
        context.royaleDataStore.edit { it[keyLastKnownRank] = rank }
    }

    suspend fun setLastUsername(name: String) {
        context.royaleDataStore.edit { it[keyLastUsername] = name }
    }
}
