package com.example.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FamilyProfilesState(
    val profiles: List<FamilyProfile> = listOf(FamilyProfile.createDefaultSelf()),
    val activeProfileId: String = FamilyProfile.DEFAULT_SELF_ID,
    val legacyMigratedToSelf: Boolean = true
) {
    val activeProfile: FamilyProfile
        get() = profiles.firstOrNull { it.id == activeProfileId }
            ?: profiles.firstOrNull { it.isDefault }
            ?: FamilyProfile.createDefaultSelf()

    val isViewingDependent: Boolean
        get() = activeProfile.id != FamilyProfile.DEFAULT_SELF_ID
}

/**
 * Manages the user's family profiles ("Self" + Mom/Dad/Child/Spouse/Other) and guarantees
 * safe migration of existing user data into the default "Self" profile without data loss,
 * alongside complete local storage cleanup on secondary profile deletion.
 */
class FamilyProfileManager(
    context: Context,
    private val authUserId: String
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(
        "medz_family_profiles_$authUserId",
        Context.MODE_PRIVATE
    )

    private val _state = MutableStateFlow(loadAndMigrateState())
    val state: StateFlow<FamilyProfilesState> = _state.asStateFlow()

    private fun loadAndMigrateState(): FamilyProfilesState {
        val migrated = runCatching { prefs.getBoolean(KEY_LEGACY_SELF_MIGRATED, false) }.getOrDefault(false)
        val rawProfiles = runCatching { prefs.getString(KEY_PROFILES_JSON, null) }.getOrNull()
        val profiles = FamilyProfileJson.fromJsonString(rawProfiles)
        val rawActiveId = runCatching {
            prefs.getString(KEY_ACTIVE_PROFILE_ID, FamilyProfile.DEFAULT_SELF_ID)
        }.getOrNull() ?: FamilyProfile.DEFAULT_SELF_ID
        val validActiveId = if (profiles.any { it.id == rawActiveId }) rawActiveId else FamilyProfile.DEFAULT_SELF_ID

        if (!migrated || rawProfiles.isNullOrBlank()) {
            // Safe idempotent migration: existing Self account prefs (`medz_app_prefs_<uid>`)
            // and Firestore `users/<uid>` remain cleanly mapped to profileId = "self".
            prefs.edit()
                .putString(KEY_PROFILES_JSON, FamilyProfileJson.toJsonString(profiles))
                .putString(KEY_ACTIVE_PROFILE_ID, validActiveId)
                .putBoolean(KEY_LEGACY_SELF_MIGRATED, true)
                .apply()
        }

        return FamilyProfilesState(
            profiles = profiles,
            activeProfileId = validActiveId,
            legacyMigratedToSelf = true
        )
    }

    fun switchProfile(profileId: String) {
        val current = _state.value
        val target = current.profiles.firstOrNull { it.id == profileId } ?: return
        prefs.edit().putString(KEY_ACTIVE_PROFILE_ID, target.id).apply()
        _state.value = current.copy(activeProfileId = target.id)
    }

    fun addMember(
        name: String,
        relationship: String,
        age: Int?,
        dob: String?,
        bloodGroup: String?,
        switchToNew: Boolean = true
    ): FamilyProfile {
        val newMember = FamilyProfile.createMember(
            name = name,
            relationship = relationship,
            age = age,
            dob = dob,
            bloodGroup = bloodGroup
        )
        val updatedList = _state.value.profiles + newMember
        val nextActiveId = if (switchToNew) newMember.id else _state.value.activeProfileId
        prefs.edit()
            .putString(KEY_PROFILES_JSON, FamilyProfileJson.toJsonString(updatedList))
            .putString(KEY_ACTIVE_PROFILE_ID, nextActiveId)
            .apply()
        _state.value = _state.value.copy(
            profiles = updatedList,
            activeProfileId = nextActiveId
        )
        return newMember
    }

    fun updateMember(
        profileId: String,
        name: String,
        relationship: String,
        age: Int?,
        dob: String?,
        bloodGroup: String?
    ) {
        val updatedList = _state.value.profiles.map { p ->
            if (p.id == profileId) {
                p.copy(
                    name = name.trim().ifBlank { if (p.isDefault) "Self" else p.relationship },
                    relationship = if (p.isDefault) "Self" else relationship.trim().ifBlank { p.relationship },
                    age = age,
                    dob = dob?.trim()?.takeIf { it.isNotBlank() },
                    bloodGroup = bloodGroup?.trim()?.takeIf { it.isNotBlank() }
                )
            } else {
                p
            }
        }
        prefs.edit()
            .putString(KEY_PROFILES_JSON, FamilyProfileJson.toJsonString(updatedList))
            .apply()
        _state.value = _state.value.copy(profiles = updatedList)
    }

    fun deleteMember(profileId: String) {
        if (profileId == FamilyProfile.DEFAULT_SELF_ID) return
        val current = _state.value
        val updatedList = current.profiles.filterNot { it.id == profileId }
        val nextActiveId = if (current.activeProfileId == profileId) {
            FamilyProfile.DEFAULT_SELF_ID
        } else {
            current.activeProfileId
        }

        // Completely wipe isolated local storage for the deleted dependent profile
        appContext.getSharedPreferences(prefsKeyForProfileApp(authUserId, profileId), Context.MODE_PRIVATE)
            .edit().clear().apply()
        appContext.getSharedPreferences(prefsKeyForProfileVault(authUserId, profileId), Context.MODE_PRIVATE)
            .edit().clear().apply()
        appContext.getSharedPreferences(EmergencyIdCache.prefsName(authUserId, profileId), Context.MODE_PRIVATE)
            .edit().clear().apply()

        prefs.edit()
            .putString(KEY_PROFILES_JSON, FamilyProfileJson.toJsonString(updatedList))
            .putString(KEY_ACTIVE_PROFILE_ID, nextActiveId)
            .apply()
        _state.value = current.copy(
            profiles = updatedList,
            activeProfileId = nextActiveId
        )
    }

    fun syncSelfMetadataFromCloud(
        age: Int?,
        bloodGroup: String?
    ) {
        val current = _state.value
        val self = current.profiles.firstOrNull { it.isDefault } ?: return
        val updatedSelf = self.copy(
            age = age ?: self.age,
            bloodGroup = bloodGroup?.takeIf { it.isNotBlank() } ?: self.bloodGroup
        )
        if (updatedSelf == self) return
        val updatedList = current.profiles.map { if (it.isDefault) updatedSelf else it }
        prefs.edit()
            .putString(KEY_PROFILES_JSON, FamilyProfileJson.toJsonString(updatedList))
            .apply()
        _state.value = current.copy(profiles = updatedList)
    }

    fun clearAllFamilyData() {
        _state.value.profiles
            .filterNot { it.isDefault }
            .forEach { member ->
                appContext.getSharedPreferences(prefsKeyForProfileApp(authUserId, member.id), Context.MODE_PRIVATE)
                    .edit().clear().apply()
                appContext.getSharedPreferences(prefsKeyForProfileVault(authUserId, member.id), Context.MODE_PRIVATE)
                    .edit().clear().apply()
                appContext.getSharedPreferences(EmergencyIdCache.prefsName(authUserId, member.id), Context.MODE_PRIVATE)
                    .edit().clear().apply()
            }
        appContext.getSharedPreferences(EmergencyIdCache.prefsName(authUserId, FamilyProfile.DEFAULT_SELF_ID), Context.MODE_PRIVATE)
            .edit().clear().apply()
        prefs.edit().clear().apply()
        _state.value = FamilyProfilesState()
    }

    companion object {
        private const val KEY_PROFILES_JSON = "family_profiles_json"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
        private const val KEY_LEGACY_SELF_MIGRATED = "legacy_self_migrated_v1"

        fun appPreferencesStorageId(authUserId: String, profileId: String): String {
            return if (profileId == FamilyProfile.DEFAULT_SELF_ID) {
                authUserId
            } else {
                "${authUserId}__profile_$profileId"
            }
        }

        fun prefsKeyForProfileApp(authUserId: String, profileId: String): String {
            return "medz_app_prefs_${appPreferencesStorageId(authUserId, profileId)}"
        }

        fun prefsKeyForProfileVault(authUserId: String, profileId: String): String {
            return "medz_profile_data_${authUserId}_$profileId"
        }
    }
}
