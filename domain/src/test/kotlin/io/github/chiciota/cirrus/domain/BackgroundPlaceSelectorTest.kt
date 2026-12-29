package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.SavedPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackgroundPlaceSelectorTest {

    private val cluj = SavedPlace(1L, "Cluj-Napoca", 46.77, 23.59, "RO", sortOrder = 1)
    private val brasov = SavedPlace(2L, "Brașov", 45.65, 25.61, "RO", sortOrder = 0)
    private val here = SavedPlace(3L, "Iași", 47.16, 27.59, "RO", isCurrentLocation = true, sortOrder = 2)

    @Test
    fun chosenCityWinsOverTheLocation() {
        assertEquals(cluj, BackgroundPlaceSelector.select(listOf(brasov, cluj, here), 1L))
    }

    @Test
    fun lastKnownLocationIsUsedByDefaultAndAfterTheChosenCityWasDeleted() {
        assertEquals(here, BackgroundPlaceSelector.select(listOf(brasov, cluj, here), null))
        assertEquals(here, BackgroundPlaceSelector.select(listOf(brasov, here), 1L))
    }

    @Test
    fun withoutALocationTheFirstCityInTheListIsUsed() {
        assertEquals(brasov, BackgroundPlaceSelector.select(listOf(cluj, brasov), null))
        assertNull(BackgroundPlaceSelector.select(emptyList(), 1L))
    }
}
