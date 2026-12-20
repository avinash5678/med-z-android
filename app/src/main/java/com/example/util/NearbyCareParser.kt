package com.example.util

import com.example.data.model.CareCategory
import com.example.data.model.CareSortOption
import com.example.data.model.GroundingSourceLink
import com.example.data.model.NearbyCarePlace
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Pure Kotlin helper for parsing grounded nearby lab/doctor responses from Gemini,
 * sorting verified results, and constructing safe Google Maps direction links.
 */
object NearbyCareParser {

    fun extractJsonBlock(rawText: String): String? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return null
        val fenced = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
            .find(trimmed)?.groupValues?.getOrNull(1)?.trim()
        val candidate = fenced ?: trimmed
        val startObj = candidate.indexOf('{')
        val endObj = candidate.lastIndexOf('}')
        if (startObj >= 0 && endObj > startObj) {
            return candidate.substring(startObj, endObj + 1)
        }
        val startArr = candidate.indexOf('[')
        val endArr = candidate.lastIndexOf(']')
        if (startArr >= 0 && endArr > startArr) {
            return candidate.substring(startArr, endArr + 1)
        }
        return null
    }

    fun parsePlaces(
        rawText: String,
        category: CareCategory,
        specialtyFilter: String?,
        groundingSources: List<GroundingSourceLink>,
        usedMapsGrounding: Boolean
    ): List<NearbyCarePlace> {
        val jsonStr = extractJsonBlock(rawText)
        val parsed = if (jsonStr != null) {
            parsePlacesFromJson(jsonStr, category, specialtyFilter, groundingSources, usedMapsGrounding)
        } else {
            emptyList()
        }
        if (parsed.isNotEmpty()) return parsed

        // Strictly grounded fallback: use only real returned grounding chunks (never fabricated items!)
        return groundingSources
            .mapNotNull { src ->
                val cleanUri = ExternalUrlHelper.sanitizeWebUrl(src.uri) ?: return@mapNotNull null
                if (src.title.isBlank()) return@mapNotNull null
                src.copy(uri = cleanUri)
            }
            .distinctBy { it.title.lowercase() }
            .take(10)
            .mapIndexed { idx, src ->
                NearbyCarePlace(
                    id = "ground_${category.name.lowercase()}_$idx",
                    name = src.title.trim(),
                    categoryOrSpecialty = if (category == CareCategory.LABS) {
                        "Diagnostic Lab"
                    } else {
                        specialtyFilter?.takeIf { it.isNotBlank() } ?: "Doctor / Clinic"
                    },
                    mapsUri = if (src.uri.contains("google.com/maps", ignoreCase = true) ||
                        src.uri.contains("maps.app.goo.gl", ignoreCase = true)
                    ) src.uri else null,
                    sourceLabel = if (usedMapsGrounding) "Google Maps" else "Web listing"
                )
            }
    }

    private fun parsePlacesFromJson(
        jsonStr: String,
        category: CareCategory,
        specialtyFilter: String?,
        groundingSources: List<GroundingSourceLink>,
        usedMapsGrounding: Boolean
    ): List<NearbyCarePlace> {
        return try {
            val array: JSONArray = if (jsonStr.startsWith("[")) {
                JSONArray(jsonStr)
            } else {
                val root = JSONObject(jsonStr)
                root.optJSONArray("places")
                    ?: root.optJSONArray("results")
                    ?: root.optJSONArray("items")
                    ?: return emptyList()
            }

            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue

                    val rawCategory = obj.optString("specialty").ifBlank {
                        obj.optString("category")
                    }.trim().ifBlank {
                        if (category == CareCategory.LABS) "Diagnostic Lab"
                        else specialtyFilter?.takeIf { it.isNotBlank() } ?: "Clinic"
                    }

                    val rating = obj.optDouble("rating", Double.NaN).takeIf { !it.isNaN() && it in 1.0..5.0 }
                    val reviewCount = obj.optInt("reviewCount", -1).takeIf { it >= 0 }
                        ?: obj.optInt("reviews", -1).takeIf { it >= 0 }
                    val distanceKm = obj.optDouble("distanceKm", Double.NaN).takeIf { !it.isNaN() && it >= 0.0 }

                    val rawUri = ExternalUrlHelper.sanitizeWebUrl(
                        obj.optString("mapsUrl").ifBlank { obj.optString("mapsUri") }
                    )
                    val matchedChunkUri = ExternalUrlHelper.sanitizeWebUrl(
                        groundingSources.firstOrNull { chunk ->
                            val cTitle = chunk.title.lowercase()
                            val nLower = name.lowercase()
                            cTitle.contains(nLower) || nLower.contains(cTitle)
                        }?.uri
                    )

                    val isNabl = if (obj.has("nablAccredited") && !obj.isNull("nablAccredited")) {
                        obj.optBoolean("nablAccredited")
                    } else null
                    val homeColl = if (obj.has("homeCollection") && !obj.isNull("homeCollection")) {
                        obj.optBoolean("homeCollection")
                    } else null

                    add(
                        NearbyCarePlace(
                            id = "care_${category.name.lowercase()}_$i",
                            name = name,
                            categoryOrSpecialty = rawCategory,
                            rating = rating,
                            reviewCount = reviewCount,
                            address = obj.optString("address").trim().takeIf { it.isNotBlank() && !it.equals("null", true) },
                            openStatus = obj.optString("openStatus").trim().takeIf { it.isNotBlank() && !it.equals("null", true) },
                            hours = obj.optString("hours").trim().takeIf { it.isNotBlank() && !it.equals("null", true) },
                            isNablAccredited = isNabl,
                            homeCollectionAvailable = homeColl,
                            mapsUri = rawUri ?: matchedChunkUri,
                            distanceKm = distanceKm,
                            sourceLabel = if (usedMapsGrounding) "Google Maps" else "Google Search"
                        )
                    )
                }
            }.distinctBy { it.name.lowercase() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun sortPlaces(places: List<NearbyCarePlace>, sortOption: CareSortOption): List<NearbyCarePlace> {
        return when (sortOption) {
            CareSortOption.TOP_RATED -> places.sortedWith(
                compareByDescending<NearbyCarePlace> { it.rating ?: -1.0 }
                    .thenByDescending { it.reviewCount ?: -1 }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
            )
            CareSortOption.NEAREST -> places.sortedWith(
                compareBy<NearbyCarePlace> { it.distanceKm ?: Double.MAX_VALUE }
                    .thenByDescending { it.rating ?: -1.0 }
            )
        }
    }

    fun buildMapsSearchUrl(place: NearbyCarePlace, areaHint: String?): String {
        val existing = ExternalUrlHelper.sanitizeWebUrl(place.mapsUri)
        if (existing != null) return existing
        val query = listOfNotNull(place.name, place.address ?: areaHint).joinToString(" ")
        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault(place.name)
        return "https://www.google.com/maps/search/?api=1&query=$encoded"
    }
}
