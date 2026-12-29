package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.SavedPlace

/** The city shown by the widget and used by notifications. */
object BackgroundPlaceSelector {

    /**
     * The chosen city while it is still saved, otherwise the last known location. Without a saved
     * location, the first city in the list.
     */
    fun select(places: List<SavedPlace>, fixedPlaceId: Long?): SavedPlace? =
        places.firstOrNull { it.id == fixedPlaceId }
            ?: places.firstOrNull { it.isCurrentLocation }
            ?: places.minByOrNull { it.sortOrder }
}
