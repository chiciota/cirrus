package io.github.chiciota.cirrus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CountyLocatorTest {

    private val locator = CountyLocator.default()

    @Test
    fun loadsAllFortyTwoRomanianCounties() {
        assertEquals(42, locator.countyCount)
    }

    @Test
    fun resolvesAllRequiredPlanCitiesAccurately() {
        // Bucharest (inside the Ilfov hole -> must return RO321, NOT RO322!)
        val bucharest = locator.findCounty(44.4268, 26.1025)
        assertEquals(CountyMatch("RO321", "București"), bucharest)

        // Voluntari (Ilfov, immediately northeast of Bucharest)
        val voluntari = locator.findCounty(44.4925, 26.1914)
        assertEquals(CountyMatch("RO322", "Ilfov"), voluntari)

        // Otopeni (Ilfov, immediately north of Bucharest)
        val otopeni = locator.findCounty(44.5500, 26.0700)
        assertEquals(CountyMatch("RO322", "Ilfov"), otopeni)

        // Mangalia (Constanța, Black Sea coast)
        val mangalia = locator.findCounty(43.8172, 28.5828, countryCode = "RO")
        assertEquals(CountyMatch("RO223", "Constanța"), mangalia)

        // Sulina (Tulcea, Danube Delta / Black Sea coast)
        val sulina = locator.findCounty(45.1558, 29.6536, countryCode = "RO")
        assertEquals(CountyMatch("RO225", "Tulcea"), sulina)

        // Giurgiu (Giurgiu, Danube border)
        val giurgiu = locator.findCounty(43.9037, 25.9699, countryCode = "RO")
        assertEquals(CountyMatch("RO314", "Giurgiu"), giurgiu)

        // Orșova (Mehedinți, Danube border)
        val orsova = locator.findCounty(44.7253, 22.3961, countryCode = "RO")
        assertEquals(CountyMatch("RO413", "Mehedinți"), orsova)

        // Sofia (Bulgaria -> must be null)
        assertNull(locator.findCounty(42.6977, 23.3219, countryCode = "BG"))
        assertNull(locator.findCounty(42.6977, 23.3219, countryCode = null))

        // Chișinău (Moldova -> must be null)
        assertNull(locator.findCounty(47.0105, 28.8638, countryCode = "MD"))
        assertNull(locator.findCounty(47.0105, 28.8638, countryCode = null))
    }

    @Test
    fun coastalFallbackWithinFiveKmRequiresKnownRomaniaCountry() {
        // ~2 km offshore in the Black Sea east of Mangalia
        val offshoreLat = 43.8172
        val offshoreLon = 28.6150

        // Unknown country -> MUST NOT guess
        assertNull(locator.findCounty(offshoreLat, offshoreLon, countryCode = null))

        // Foreign country -> MUST NOT match Romania
        assertNull(locator.findCounty(offshoreLat, offshoreLon, countryCode = "BG"))

        // Known Romania ("RO") within 5 km -> resolves nearest coastal county (Constanța)
        val match = locator.findCounty(offshoreLat, offshoreLon, countryCode = "RO")
        assertNotNull(match)
        assertEquals(CountyMatch("RO223", "Constanța"), match)

        // > 5 km offshore (~12 km east of Mangalia) -> must stay null even with country="RO"
        assertNull(locator.findCounty(43.8172, 28.7500, countryCode = "RO"))
    }
}
