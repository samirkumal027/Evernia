package com.example.app

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.CustomToolEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.everniaDataStore by preferencesDataStore(name = "evernia_world_prefs")

data class UserPrefs(
    val themeMode: String = "dark", // light, dark, system, rgb
    val accentKey: String = "aurora",
    val language: String = "en",
    val fontKey: String = "plus_jakarta_sans",
    val fontScaleKey: String = "normal", // small, normal, large, xlarge
    val reducedMotion: Boolean = false,
    val guestMode: Boolean = false,
    val guestName: String = "",
    val guestPhotoUri: String = "",
    val claimedUsernames: Set<String> = emptySet(),
    val completedProfileUids: Set<String> = emptySet(),
    val userRealName: String = "",
    val userHandle: String = "",
    val userDob: String = "",
    val recentToolIds: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val customTools: List<CustomToolEntry> = emptyList(),
    val fontSizeSp: Int = 16,
    val readerDarkMode: Boolean = true,
)

private fun parseCustomTools(raw: String?): List<CustomToolEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                val name = obj.optString("name").ifBlank { continue }
                add(
                    CustomToolEntry(
                        id = id,
                        name = name,
                        description = obj.optString("description"),
                        deptId = obj.optString("deptId", "everyday_tools"),
                        actionType = obj.optString("actionType", "ai_prompt"),
                        targetValue = obj.optString("targetValue"),
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

private fun encodeCustomTools(list: List<CustomToolEntry>): String {
    val arr = JSONArray()
    list.forEach { item ->
        arr.put(
            JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("description", item.description)
                put("deptId", item.deptId)
                put("actionType", item.actionType)
                put("targetValue", item.targetValue)
            }
        )
    }
    return arr.toString()
}

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_KEY = stringPreferencesKey("accent_key")
        val LANGUAGE = stringPreferencesKey("language")
        val FONT_KEY = stringPreferencesKey("font_key")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val GUEST_MODE = booleanPreferencesKey("guest_mode")
        val GUEST_NAME = stringPreferencesKey("guest_name")
        val GUEST_PHOTO_URI = stringPreferencesKey("guest_photo_uri")
        val CLAIMED_USERNAMES = stringPreferencesKey("claimed_usernames")
        val COMPLETED_PROFILE_UIDS = stringPreferencesKey("completed_profile_uids")
        val USER_REAL_NAME = stringPreferencesKey("user_real_name")
        val USER_HANDLE = stringPreferencesKey("user_handle")
        val USER_DOB = stringPreferencesKey("user_dob")
        val RECENT_TOOLS = stringPreferencesKey("recent_tools")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val CUSTOM_TOOLS = stringPreferencesKey("custom_tools_json")
        val FONT_SIZE_SP = stringPreferencesKey("font_size_sp")
        val READER_DARK = booleanPreferencesKey("reader_dark")
    }

    val prefsFlow: Flow<UserPrefs> = context.everniaDataStore.data.map { p ->
        UserPrefs(
            themeMode = p[Keys.THEME_MODE] ?: "dark",
            accentKey = p[Keys.ACCENT_KEY] ?: "aurora",
            language = p[Keys.LANGUAGE] ?: "en",
            fontKey = p[Keys.FONT_KEY] ?: "plus_jakarta_sans",
            fontScaleKey = p[Keys.FONT_SCALE] ?: "normal",
            reducedMotion = p[Keys.REDUCED_MOTION] ?: false,
            guestMode = p[Keys.GUEST_MODE] ?: false,
            guestName = p[Keys.GUEST_NAME].orEmpty(),
            guestPhotoUri = p[Keys.GUEST_PHOTO_URI].orEmpty(),
            claimedUsernames = p[Keys.CLAIMED_USERNAMES]
                ?.split("|")
                ?.map { it.trim().lowercase() }
                ?.filter { it.isNotBlank() }
                ?.toSet() ?: emptySet(),
            completedProfileUids = p[Keys.COMPLETED_PROFILE_UIDS]
                ?.split("|")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.toSet() ?: emptySet(),
            userRealName = p[Keys.USER_REAL_NAME].orEmpty(),
            userHandle = p[Keys.USER_HANDLE].orEmpty(),
            userDob = p[Keys.USER_DOB].orEmpty(),
            recentToolIds = p[Keys.RECENT_TOOLS]?.split(",")?.filter { it.isNotBlank() } ?: emptyList(),
            recentSearches = p[Keys.RECENT_SEARCHES]?.split("|")?.filter { it.isNotBlank() } ?: emptyList(),
            customTools = parseCustomTools(p[Keys.CUSTOM_TOOLS]),
            fontSizeSp = p[Keys.FONT_SIZE_SP]?.toIntOrNull()?.coerceIn(13, 24) ?: 16,
            readerDarkMode = p[Keys.READER_DARK] ?: true,
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.everniaDataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setAccentKey(key: String) {
        context.everniaDataStore.edit { it[Keys.ACCENT_KEY] = key }
    }

    suspend fun setLanguage(lang: String) {
        context.everniaDataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setFontKey(fontKey: String) {
        context.everniaDataStore.edit { it[Keys.FONT_KEY] = fontKey }
    }

    suspend fun setFontScaleKey(scaleKey: String) {
        context.everniaDataStore.edit { it[Keys.FONT_SCALE] = scaleKey }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.everniaDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun addCustomTool(entry: CustomToolEntry) {
        context.everniaDataStore.edit { p ->
            val current = parseCustomTools(p[Keys.CUSTOM_TOOLS])
            val updated = listOf(entry) + current.filterNot { it.id == entry.id }
            p[Keys.CUSTOM_TOOLS] = encodeCustomTools(updated.take(250))
        }
    }

    suspend fun deleteCustomTool(toolId: String) {
        context.everniaDataStore.edit { p ->
            val current = parseCustomTools(p[Keys.CUSTOM_TOOLS])
            p[Keys.CUSTOM_TOOLS] = encodeCustomTools(current.filterNot { it.id == toolId })
        }
    }

    suspend fun setGuestSession(name: String, photoUri: String) {
        val cleanName = name.trim().take(36)
        val normKey = com.example.data.UsernameRules.normalizeKey(cleanName)
        context.everniaDataStore.edit {
            it[Keys.GUEST_MODE] = true
            it[Keys.GUEST_NAME] = cleanName
            it[Keys.GUEST_PHOTO_URI] = photoUri
            if (normKey.isNotBlank()) {
                val existing = it[Keys.CLAIMED_USERNAMES]?.split("|")?.filter { s -> s.isNotBlank() }?.toSet() ?: emptySet()
                it[Keys.CLAIMED_USERNAMES] = (existing + normKey).take(500).joinToString("|")
            }
        }
    }

    suspend fun updateGuestName(name: String) {
        val cleanName = name.trim().take(36)
        val normKey = com.example.data.UsernameRules.normalizeKey(cleanName)
        context.everniaDataStore.edit {
            it[Keys.GUEST_NAME] = cleanName
            if (normKey.isNotBlank()) {
                val existing = it[Keys.CLAIMED_USERNAMES]?.split("|")?.filter { s -> s.isNotBlank() }?.toSet() ?: emptySet()
                it[Keys.CLAIMED_USERNAMES] = (existing + normKey).take(500).joinToString("|")
            }
        }
    }

    suspend fun registerClaimedUsernameLocal(username: String) {
        val normKey = com.example.data.UsernameRules.normalizeKey(username)
        if (normKey.isBlank()) return
        context.everniaDataStore.edit {
            val existing = it[Keys.CLAIMED_USERNAMES]?.split("|")?.filter { s -> s.isNotBlank() }?.toSet() ?: emptySet()
            it[Keys.CLAIMED_USERNAMES] = (existing + normKey).take(500).joinToString("|")
        }
    }

    suspend fun updateGuestPhoto(photoUri: String) {
        context.everniaDataStore.edit { it[Keys.GUEST_PHOTO_URI] = photoUri }
    }

    suspend fun clearGuestSession() {
        context.everniaDataStore.edit { it[Keys.GUEST_MODE] = false }
    }

    suspend fun saveCompletedUserProfile(
        uid: String,
        realName: String,
        username: String,
        dob: String,
    ) {
        val cleanUid = uid.trim()
        val cleanReal = realName.trim().take(80)
        val cleanHandle = username.trim().take(36)
        val cleanDob = dob.trim().take(20)
        val normKey = com.example.data.UsernameRules.normalizeKey(cleanHandle)
        context.everniaDataStore.edit { p ->
            if (cleanUid.isNotBlank()) {
                val existingUids = p[Keys.COMPLETED_PROFILE_UIDS]?.split("|")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
                p[Keys.COMPLETED_PROFILE_UIDS] = (existingUids + cleanUid).joinToString("|")
            }
            p[Keys.USER_REAL_NAME] = cleanReal
            p[Keys.USER_HANDLE] = cleanHandle
            p[Keys.USER_DOB] = cleanDob
            if (normKey.isNotBlank()) {
                val existingNames = p[Keys.CLAIMED_USERNAMES]?.split("|")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
                p[Keys.CLAIMED_USERNAMES] = (existingNames + normKey).take(500).joinToString("|")
            }
        }
    }

    suspend fun recordRecentTool(toolId: String) {
        context.everniaDataStore.edit { p ->
            val current = p[Keys.RECENT_TOOLS]?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
            val updated = (listOf(toolId) + current.filterNot { it == toolId }).take(20)
            p[Keys.RECENT_TOOLS] = updated.joinToString(",")
        }
    }

    suspend fun recordRecentSearch(query: String) {
        val clean = query.trim().take(100)
        if (clean.isBlank()) return
        context.everniaDataStore.edit { p ->
            val current = p[Keys.RECENT_SEARCHES]?.split("|")?.filter { it.isNotBlank() } ?: emptyList()
            val updated = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) }).take(20)
            p[Keys.RECENT_SEARCHES] = updated.joinToString("|")
        }
    }

    suspend fun setReaderPreferences(fontSizeSp: Int, darkMode: Boolean) {
        context.everniaDataStore.edit {
            it[Keys.FONT_SIZE_SP] = fontSizeSp.coerceIn(13, 24).toString()
            it[Keys.READER_DARK] = darkMode
        }
    }
}
