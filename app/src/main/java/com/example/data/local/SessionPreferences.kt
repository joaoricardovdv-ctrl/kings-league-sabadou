package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kings_sabadou_prefs")

enum class UserRole {
    NONE,
    DIRECTOR,
    PLAYER
}

enum class ThemePreference(val label: String) {
    CLUB_CHAMELEON("Identidade do Meu Time"),
    CLASSIC_KINGS("Clássico Kings Sabadou"),
    DARK("Modo Escuro"),
    LIGHT("Modo Claro")
}

data class SessionState(
    val role: UserRole = UserRole.NONE,
    val playerId: Long? = null,
    val linkedPlayerDocId: String? = null,
    val googleEmail: String? = null,
    val themePreference: ThemePreference = ThemePreference.CLUB_CHAMELEON,
    val masterPassword: String = "123456",
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L,
    val customPosterUri: String? = null,
    val notifyRoundUpdates: Boolean = true,
    val notifyPush: Boolean = true,
    val notifyEmail: Boolean = false,
    val notifyWhatsapp: Boolean = true,
    val whatsappPhone: String = ""
)

class SessionPreferences(private val context: Context) {

    private object Keys {
        val ROLE = stringPreferencesKey("session_role")
        val PLAYER_ID = longPreferencesKey("session_player_id")
        val LINKED_PLAYER_DOC_ID = stringPreferencesKey("session_player_doc_id")
        val GOOGLE_EMAIL = stringPreferencesKey("session_google_email")
        val THEME_PREF = stringPreferencesKey("theme_preference")
        val MASTER_PASSWORD = stringPreferencesKey("master_password")
        val FAILED_ATTEMPTS = intPreferencesKey("failed_attempts")
        val LOCKOUT_UNTIL = longPreferencesKey("lockout_until")
        val CUSTOM_POSTER_URI = stringPreferencesKey("custom_poster_uri")
        val NOTIFY_ROUNDS = booleanPreferencesKey("notify_rounds")
        val NOTIFY_PUSH = booleanPreferencesKey("notify_push")
        val NOTIFY_EMAIL = booleanPreferencesKey("notify_email")
        val NOTIFY_WHATSAPP = booleanPreferencesKey("notify_whatsapp")
        val WHATSAPP_PHONE = stringPreferencesKey("whatsapp_phone")
    }

    val sessionFlow: Flow<SessionState> = context.dataStore.data.map { prefs ->
        val role = runCatching {
            UserRole.valueOf(prefs[Keys.ROLE] ?: UserRole.NONE.name)
        }.getOrDefault(UserRole.NONE)

        val themePref = runCatching {
            ThemePreference.valueOf(prefs[Keys.THEME_PREF] ?: ThemePreference.CLUB_CHAMELEON.name)
        }.getOrDefault(ThemePreference.CLUB_CHAMELEON)

        SessionState(
            role = role,
            playerId = prefs[Keys.PLAYER_ID]?.takeIf { it > 0L },
            linkedPlayerDocId = prefs[Keys.LINKED_PLAYER_DOC_ID]?.takeIf { it.isNotBlank() },
            googleEmail = prefs[Keys.GOOGLE_EMAIL],
            themePreference = themePref,
            masterPassword = prefs[Keys.MASTER_PASSWORD] ?: "123456",
            failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockoutUntilMillis = prefs[Keys.LOCKOUT_UNTIL] ?: 0L,
            customPosterUri = prefs[Keys.CUSTOM_POSTER_URI],
            notifyRoundUpdates = prefs[Keys.NOTIFY_ROUNDS] ?: true,
            notifyPush = prefs[Keys.NOTIFY_PUSH] ?: true,
            notifyEmail = prefs[Keys.NOTIFY_EMAIL] ?: false,
            notifyWhatsapp = prefs[Keys.NOTIFY_WHATSAPP] ?: true,
            whatsappPhone = prefs[Keys.WHATSAPP_PHONE] ?: ""
        )
    }

    suspend fun latestSnapshot(): SessionState = sessionFlow.first()

    suspend fun loginAsDirector() {
        context.dataStore.edit { prefs ->
            prefs[Keys.ROLE] = UserRole.DIRECTOR.name
            prefs.remove(Keys.PLAYER_ID)
            prefs.remove(Keys.LINKED_PLAYER_DOC_ID)
            prefs.remove(Keys.GOOGLE_EMAIL)
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun loginAsPlayer(playerId: Long, googleEmail: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ROLE] = UserRole.PLAYER.name
            prefs[Keys.PLAYER_ID] = playerId
            prefs[Keys.GOOGLE_EMAIL] = googleEmail
        }
    }

    suspend fun loginAsPlayerDoc(playerDocId: String, googleEmail: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ROLE] = UserRole.PLAYER.name
            prefs[Keys.LINKED_PLAYER_DOC_ID] = playerDocId
            prefs[Keys.GOOGLE_EMAIL] = googleEmail
        }
    }

    suspend fun logout() {
        context.dataStore.edit { prefs ->
            prefs[Keys.ROLE] = UserRole.NONE.name
            prefs.remove(Keys.PLAYER_ID)
            prefs.remove(Keys.LINKED_PLAYER_DOC_ID)
            prefs.remove(Keys.GOOGLE_EMAIL)
        }
    }

    suspend fun recordFailedPasswordAttempt(attempts: Int, lockoutUntilMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = attempts
            prefs[Keys.LOCKOUT_UNTIL] = lockoutUntilMillis
        }
    }

    suspend fun resetPasswordLockout() {
        context.dataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_PREF] = preference.name
        }
    }

    suspend fun setMasterPassword(newPassword: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MASTER_PASSWORD] = newPassword
        }
    }

    suspend fun setCustomPosterUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri.isNullOrBlank()) prefs.remove(Keys.CUSTOM_POSTER_URI)
            else prefs[Keys.CUSTOM_POSTER_URI] = uri
        }
    }

    suspend fun updateNotifications(
        roundUpdates: Boolean,
        push: Boolean,
        email: Boolean,
        whatsapp: Boolean,
        whatsappPhone: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFY_ROUNDS] = roundUpdates
            prefs[Keys.NOTIFY_PUSH] = push
            prefs[Keys.NOTIFY_EMAIL] = email
            prefs[Keys.NOTIFY_WHATSAPP] = whatsapp
            prefs[Keys.WHATSAPP_PHONE] = whatsappPhone
        }
    }
}
