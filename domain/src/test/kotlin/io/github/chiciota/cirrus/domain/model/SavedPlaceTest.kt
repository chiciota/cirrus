package io.github.chiciota.cirrus.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SavedPlaceTest {

    @Test
    fun defaultsAreInitializedCleanly() {
        val place = SavedPlace(
            name = "Bucharest",
            latitude = 44.43,
            longitude = 26.10,
        )

        assertEquals(0L, place.id)
        assertEquals("Bucharest", place.name)
        assertNull(place.countryCode)
        assertNull(place.countyCode)
        assertFalse(place.isCurrentLocation)
        assertEquals(0, place.sortOrder)
    }

    @Test
    fun weatherModelsMatchPlanOrder() {
        assertEquals(
            listOf(WeatherModel.AUTO, WeatherModel.ECMWF, WeatherModel.ICON),
            WeatherModel.entries,
        )
    }
}
