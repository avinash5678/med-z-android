package com.example.util

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object FamilyRelationships {
    val PRESETS: List<String> = listOf("Self", "Mom", "Dad", "Child", "Spouse", "Other")
}

data class FamilyProfile(
    val id: String = DEFAULT_SELF_ID,
    val name: String = "Self",
    val relationship: String = "Self",
    val age: Int? = null,
    val dob: String? = null,
    val bloodGroup: String? = null,
    val isDefault: Boolean = false,
    val createdAtMs: Long = 0L
) {
    val pillDisplayName: String
        get() {
            val trimmed = name.trim()
            if (isDefault && (trimmed.isBlank() || trimmed.equals("Self", ignoreCase = true) || trimmed.equals("Med Z Member", ignoreCase = true))) {
                return "Self"
            }
            return trimmed.split(Regex("\\s+")).firstOrNull()?.take(14)?.ifBlank { relationship } ?: relationship
        }

    val bannerDisplayName: String
        get() = name.trim().ifBlank { relationship }

    val initials: String
        get() {
            val source = name.trim().takeIf { it.isNotBlank() && !it.equals("Med Z Member", ignoreCase = true) }
                ?: relationship
            val parts = source.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "S"
            }
        }

    companion object {
        const val DEFAULT_SELF_ID = "self"

        fun createDefaultSelf(
            name: String = "Self",
            age: Int? = null,
            bloodGroup: String? = null
        ): FamilyProfile = FamilyProfile(
            id = DEFAULT_SELF_ID,
            name = name.ifBlank { "Self" },
            relationship = "Self",
            age = age,
            bloodGroup = bloodGroup?.takeIf { it.isNotBlank() },
            isDefault = true,
            createdAtMs = 0L
        )

        fun createMember(
            name: String,
            relationship: String,
            age: Int?,
            dob: String?,
            bloodGroup: String?,
            nowMillis: Long = System.currentTimeMillis()
        ): FamilyProfile = FamilyProfile(
            id = "fam_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            name = name.trim().ifBlank { relationship.ifBlank { "Member" } },
            relationship = relationship.trim().ifBlank { "Other" },
            age = age,
            dob = dob?.trim()?.takeIf { it.isNotBlank() },
            bloodGroup = bloodGroup?.trim()?.takeIf { it.isNotBlank() },
            isDefault = false,
            createdAtMs = nowMillis
        )
    }
}

object FamilyProfileJson {

    fun toJsonString(profiles: List<FamilyProfile>): String {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("relationship", p.relationship)
                    if (p.age != null) put("age", p.age)
                    if (!p.dob.isNullOrBlank()) put("dob", p.dob)
                    if (!p.bloodGroup.isNullOrBlank()) put("bloodGroup", p.bloodGroup)
                    put("isDefault", p.isDefault)
                    put("createdAtMs", p.createdAtMs)
                }
            )
        }
        return arr.toString()
    }

    fun fromJsonString(raw: String?): List<FamilyProfile> {
        if (raw.isNullOrBlank()) return listOf(FamilyProfile.createDefaultSelf())
        return try {
            val arr = JSONArray(raw)
            val parsed = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isBlank()) continue
                    add(
                        FamilyProfile(
                            id = id,
                            name = obj.optString("name", "Self").ifBlank { "Self" },
                            relationship = obj.optString("relationship", if (id == FamilyProfile.DEFAULT_SELF_ID) "Self" else "Other"),
                            age = if (obj.has("age") && !obj.isNull("age")) obj.optInt("age") else null,
                            dob = obj.optString("dob", "").trim().takeIf { it.isNotBlank() },
                            bloodGroup = obj.optString("bloodGroup", "").trim().takeIf { it.isNotBlank() },
                            isDefault = obj.optBoolean("isDefault", id == FamilyProfile.DEFAULT_SELF_ID),
                            createdAtMs = obj.optLong("createdAtMs", 0L)
                        )
                    )
                }
            }
            if (parsed.none { it.id == FamilyProfile.DEFAULT_SELF_ID }) {
                listOf(FamilyProfile.createDefaultSelf()) + parsed
            } else {
                // Keep default Self first
                val self = parsed.first { it.id == FamilyProfile.DEFAULT_SELF_ID }.copy(isDefault = true, relationship = "Self")
                listOf(self) + parsed.filter { it.id != FamilyProfile.DEFAULT_SELF_ID }
            }
        } catch (_: Exception) {
            listOf(FamilyProfile.createDefaultSelf())
        }
    }
}
