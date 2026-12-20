package com.example

import com.example.data.model.CareCategory
import com.example.data.model.CareSortOption
import com.example.data.model.GroundingSourceLink
import com.example.data.model.NearbyCarePlace
import com.example.data.repository.DiscoveryRepository
import com.example.util.EmergencyDetector
import com.example.util.IndiaLocationValidator
import com.example.util.NearbyCareParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IndiaCareDiscoveryUnitTest {

    @Test
    fun discoveryCatalog_usesOnlyInrPricesAndIncludesAllIndianPanels() {
        val repo = DiscoveryRepository()

        assertTrue(repo.sampleMedicines.isNotEmpty())
        assertTrue(repo.sampleLabTests.isNotEmpty())

        repo.sampleMedicines.forEach { med ->
            assertFalse("Medicine ${med.name} must not contain USD", med.priceEstimate.contains('$'))
            assertTrue("Medicine ${med.name} must use INR", med.priceEstimate.contains('₹'))
        }

        repo.sampleLabTests.forEach { test ->
            assertFalse("Lab test ${test.testName} must not contain USD", test.priceEstimate.contains('$'))
            assertTrue("Lab test ${test.testName} must use INR", test.priceEstimate.contains('₹'))
        }

        val combinedNames = repo.sampleLabTests.joinToString(" | ") { it.testName.lowercase() }
        listOf("cbc", "hba1c", "lipid profile", "liver function", "kidney function", "thyroid", "vitamin d", "vitamin b12")
            .forEach { expected ->
                assertTrue("Expected panel '$expected' in India catalog", combinedNames.contains(expected))
            }

        assertTrue(DiscoveryRepository.INDIA_PRICE_DISCLAIMER.contains("India"))
    }

    @Test
    fun indiaLocationValidator_validatesPinCodesAndCities() {
        assertTrue(IndiaLocationValidator.isValidIndianPin("110001"))
        assertTrue(IndiaLocationValidator.isValidIndianPin("560038"))
        assertFalse(IndiaLocationValidator.isValidIndianPin("12345"))
        assertFalse(IndiaLocationValidator.isValidIndianPin("5600381"))
        assertFalse(IndiaLocationValidator.isValidIndianPin("Delhi"))

        assertTrue(IndiaLocationValidator.isValidLocationInput("Indiranagar, Bengaluru"))
        assertTrue(IndiaLocationValidator.isValidLocationInput("400001"))
        assertFalse(IndiaLocationValidator.isValidLocationInput("12345"))
        assertFalse(IndiaLocationValidator.isValidLocationInput("a"))
        assertEquals("Indiranagar, Bengaluru", IndiaLocationValidator.normalizeInput("  Indiranagar,   Bengaluru  "))
    }

    @Test
    fun nearbyCareParser_parsesFencedJsonWithoutFabricatingUnverifiedFields() {
        val raw = """
            Here are verified results:
            ```json
            {
              "places": [
                {
                  "name": "Example Diagnostic Lab",
                  "category": "Pathology Lab",
                  "rating": 4.6,
                  "reviewCount": 320,
                  "address": "MG Road, Bengaluru",
                  "openStatus": "Open now",
                  "nablAccredited": true,
                  "homeCollection": null,
                  "distanceKm": 1.8
                },
                {
                  "name": "Minimal Entry Lab",
                  "category": "Diagnostic Lab"
                }
              ]
            }
            ```
        """.trimIndent()

        val places = NearbyCareParser.parsePlaces(
            rawText = raw,
            category = CareCategory.LABS,
            specialtyFilter = null,
            groundingSources = listOf(
                GroundingSourceLink(
                    title = "Example Diagnostic Lab",
                    uri = "https://www.google.com/maps/place/example"
                )
            ),
            usedMapsGrounding = true
        )

        assertEquals(2, places.size)
        val first = places[0]
        assertEquals("Example Diagnostic Lab", first.name)
        assertEquals(4.6, first.rating ?: 0.0, 0.001)
        assertEquals(320, first.reviewCount)
        assertEquals(true, first.isNablAccredited)
        assertNull(first.homeCollectionAvailable)
        assertEquals("https://www.google.com/maps/place/example", first.mapsUri)
        assertEquals("Google Maps", first.sourceLabel)

        val second = places[1]
        assertNull(second.rating)
        assertNull(second.reviewCount)
        assertNull(second.isNablAccredited)
        assertNull(second.homeCollectionAvailable)
        assertNull(second.address)
    }

    @Test
    fun nearbyCareParser_fallsBackStrictlyToGroundingChunksWhenProseReturned() {
        val sources = listOf(
            GroundingSourceLink(title = "Verified Clinic A", uri = "https://maps.app.goo.gl/abc123"),
            GroundingSourceLink(title = "Info Directory", uri = "https://example.org/list"),
            GroundingSourceLink(title = "Bad Link", uri = "javascript:alert(1)")
        )

        val places = NearbyCareParser.parsePlaces(
            rawText = "I found a couple of clinics near you.",
            category = CareCategory.DOCTORS,
            specialtyFilter = "Cardiologist",
            groundingSources = sources,
            usedMapsGrounding = false
        )

        assertEquals(2, places.size)
        assertEquals("Verified Clinic A", places[0].name)
        assertEquals("Cardiologist", places[0].categoryOrSpecialty)
        assertEquals("https://maps.app.goo.gl/abc123", places[0].mapsUri)
        assertNull(places[0].rating)
        assertNull(places[1].mapsUri)
        assertEquals("Web listing", places[1].sourceLabel)
    }

    @Test
    fun nearbyCareParser_sortsByTopRatedAndNearestAndBuildsMapsUrls() {
        val p1 = NearbyCarePlace(id = "1", name = "Far High", categoryOrSpecialty = "Lab", rating = 4.9, reviewCount = 120, distanceKm = 5.2)
        val p2 = NearbyCarePlace(id = "2", name = "Near Mid", categoryOrSpecialty = "Lab", rating = 4.3, reviewCount = 400, distanceKm = 0.9)
        val p3 = NearbyCarePlace(id = "3", name = "No Metrics", categoryOrSpecialty = "Lab")

        val topRated = NearbyCareParser.sortPlaces(listOf(p3, p2, p1), CareSortOption.TOP_RATED)
        assertEquals(listOf("1", "2", "3"), topRated.map { it.id })

        val nearest = NearbyCareParser.sortPlaces(listOf(p3, p1, p2), CareSortOption.NEAREST)
        assertEquals(listOf("2", "1", "3"), nearest.map { it.id })

        val withUri = NearbyCarePlace(id = "4", name = "Test", categoryOrSpecialty = "Lab", mapsUri = "https://www.google.com/maps/place/test")
        assertEquals("https://www.google.com/maps/place/test", NearbyCareParser.buildMapsSearchUrl(withUri, "Delhi"))

        val searchUrl = NearbyCareParser.buildMapsSearchUrl(p2, "Mumbai 400001")
        assertTrue(searchUrl.startsWith("https://www.google.com/maps/search/?api=1&query="))
        assertTrue(searchUrl.contains("Near+Mid"))
        assertTrue(searchUrl.contains("Mumbai"))
    }

    @Test
    fun emergencyDetector_usesIndiaEmergencyNumbers() {
        val msg = EmergencyDetector.detectEmergency("severe chest pain right now")
        assertNotNull(msg)
        assertTrue(msg!!.contains("112"))
        assertTrue(msg.contains("108"))
        assertFalse(msg.contains("911"))
    }

    @Test
    fun nearbyCareParser_stripsUnsafeSchemesAndBuildsSafeMapsUrl() {
        val rawJson = """
            {
              "places": [
                {
                  "name": "Apollo Diagnostics",
                  "address": "Indiranagar, Bengaluru",
                  "mapsUrl": "javascript:alert(1)"
                }
              ]
            }
        """.trimIndent()
        val parsed = NearbyCareParser.parsePlaces(
            rawText = rawJson,
            category = CareCategory.LABS,
            specialtyFilter = null,
            groundingSources = listOf(
                GroundingSourceLink("Malicious", "file:///etc/hosts"),
                GroundingSourceLink("Apollo Diagnostics", "https://maps.google.com/?q=Apollo+Diagnostics")
            ),
            usedMapsGrounding = true
        )
        assertEquals(1, parsed.size)
        assertEquals("https://maps.google.com/?q=Apollo+Diagnostics", parsed.first().mapsUri)

        val unsafePlace = parsed.first().copy(mapsUri = "intent://bad")
        val fallbackMaps = NearbyCareParser.buildMapsSearchUrl(unsafePlace, "Bengaluru")
        assertTrue(fallbackMaps.startsWith("https://www.google.com/maps/search/"))
    }
}
