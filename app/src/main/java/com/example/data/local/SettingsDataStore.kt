package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ExportFormat
import com.example.data.model.SigningKeyConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "web2apk_settings")

data class AppSettingsState(
  val darkMode: Boolean = false,
  val exportFormat: ExportFormat = ExportFormat.ANDROID_ZIP,
  val signingKey: SigningKeyConfig = SigningKeyConfig(),
  val deepPackageInspection: Boolean = true,
  val customBackendUrl: String = "",
)

class SettingsDataStore(private val context: Context) {
  private object Keys {
    val DARK_MODE = booleanPreferencesKey("dark_mode")
    val EXPORT_FORMAT = stringPreferencesKey("export_format")
    val SIGNING_MODE = stringPreferencesKey("signing_mode")
    val SIGNING_ALIAS = stringPreferencesKey("signing_alias")
    val SIGNING_ORG = stringPreferencesKey("signing_org")
    val SIGNING_SHA256 = stringPreferencesKey("signing_sha256")
    val DEEP_INSPECTION = booleanPreferencesKey("deep_inspection")
    val CUSTOM_BACKEND_URL = stringPreferencesKey("custom_backend_url")
  }

  val settingsFlow: Flow<AppSettingsState> =
    context.dataStore.data.map { prefs ->
      AppSettingsState(
        darkMode = prefs[Keys.DARK_MODE] ?: false,
        exportFormat = ExportFormat.fromId(prefs[Keys.EXPORT_FORMAT] ?: ExportFormat.ANDROID_ZIP.id),
        signingKey =
          SigningKeyConfig(
            mode = prefs[Keys.SIGNING_MODE] ?: "Debug Keystore",
            alias = prefs[Keys.SIGNING_ALIAS] ?: "web2apk-upload",
            organization = prefs[Keys.SIGNING_ORG] ?: "Web2APK Studio",
            sha256Fingerprint =
              prefs[Keys.SIGNING_SHA256] ?: "A4:9F:3B:71:E2:08:4C:5D:88:1A:B2:90:C4:7E:31:55",
          ),
        deepPackageInspection = prefs[Keys.DEEP_INSPECTION] ?: true,
        customBackendUrl = prefs[Keys.CUSTOM_BACKEND_URL] ?: "",
      )
    }

  suspend fun setDarkMode(enabled: Boolean) {
    context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
  }

  suspend fun setExportFormat(format: ExportFormat) {
    context.dataStore.edit { it[Keys.EXPORT_FORMAT] = format.id }
  }

  suspend fun updateSigningKey(config: SigningKeyConfig) {
    context.dataStore.edit {
      it[Keys.SIGNING_MODE] = config.mode
      it[Keys.SIGNING_ALIAS] = config.alias
      it[Keys.SIGNING_ORG] = config.organization
      it[Keys.SIGNING_SHA256] = config.sha256Fingerprint
    }
  }

  suspend fun setDeepPackageInspection(enabled: Boolean) {
    context.dataStore.edit { it[Keys.DEEP_INSPECTION] = enabled }
  }

  suspend fun setCustomBackendUrl(url: String) {
    context.dataStore.edit { it[Keys.CUSTOM_BACKEND_URL] = url.trim() }
  }
}
