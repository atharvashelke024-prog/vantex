package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tradeVaultDataStore by preferencesDataStore(name = "tradevault_prefs")

class AppPreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val biometricEnabledKey = booleanPreferencesKey("biometric_lock_enabled")
    private val shareLinkKey = stringPreferencesKey("app_share_link")

    val themeModeFlow: Flow<ThemeMode> = context.tradeVaultDataStore.data.map { prefs ->
        val raw = prefs[themeKey] ?: ThemeMode.DARK.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.DARK
    }

    val biometricLockEnabledFlow: Flow<Boolean> = context.tradeVaultDataStore.data.map { prefs ->
        prefs[biometricEnabledKey] ?: false
    }

    val shareLinkFlow: Flow<String> = context.tradeVaultDataStore.data.map { prefs ->
        prefs[shareLinkKey]?.takeIf { it.isNotBlank() } ?: DEFAULT_SHARE_LINK
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.tradeVaultDataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.tradeVaultDataStore.edit { prefs ->
            prefs[biometricEnabledKey] = enabled
        }
    }

    suspend fun setShareLink(link: String) {
        val cleaned = link.trim().ifEmpty { DEFAULT_SHARE_LINK }
        context.tradeVaultDataStore.edit { prefs ->
            prefs[shareLinkKey] = cleaned
        }
    }

    companion object {
        const val DEFAULT_SHARE_LINK = "https://vantex.app/download"
    }
}
