package io.github.chiciota.cirrus.data.repository

import io.github.chiciota.cirrus.data.local.dao.PlaceDao
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity
import io.github.chiciota.cirrus.domain.CountyLocator
import io.github.chiciota.cirrus.domain.model.SavedPlace
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class PlaceRepository @Inject constructor(
    private val placeDao: PlaceDao,
    private val countyLocator: CountyLocator,
) {
    fun observePlaces(): Flow<List<SavedPlace>> =
        placeDao.observePlaces().map { entities -> entities.map { it.toDomain() } }

    suspend fun getPlaces(): List<SavedPlace> =
        placeDao.getPlaces().map { it.toDomain() }

    suspend fun getById(placeId: Long): SavedPlace? =
        placeDao.getById(placeId)?.toDomain()

    suspend fun upsert(place: SavedPlace): Long {
        val enriched = enrichWithCounty(place)
        return placeDao.upsert(enriched.toEntity())
    }

    suspend fun addFavorite(
        name: String,
        latitude: Double,
        longitude: Double,
        countryCode: String?,
    ): Long {
        val existing = placeDao.getPlaces()
        val nextSortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val enriched = enrichWithCounty(
            SavedPlace(
                name = name,
                latitude = latitude,
                longitude = longitude,
                countryCode = countryCode,
                isCurrentLocation = false,
                sortOrder = nextSortOrder,
            ),
        )
        return placeDao.upsert(enriched.toEntity())
    }

    suspend fun upsertCurrentLocation(
        name: String,
        latitude: Double,
        longitude: Double,
        countryCode: String?,
        countyCode: String?,
    ): Long {
        val existingCurrent = placeDao.getCurrentLocationPlace()
        val resolvedCounty = countyCode ?: countyLocator.findCounty(
            latitude = latitude,
            longitude = longitude,
            countryCode = countryCode,
        )?.nuts3Code
        val resolvedCountry = countryCode ?: if (resolvedCounty != null) "RO" else null

        if (existingCurrent != null) {
            placeDao.upsert(
                existingCurrent.copy(
                    name = name,
                    latitude = latitude,
                    longitude = longitude,
                    countryCode = resolvedCountry,
                    countyCode = resolvedCounty,
                ),
            )
            return existingCurrent.id
        }

        // Insert current location at the top (sortOrder = 0) and shift existing places down.
        val existing = placeDao.getPlaces()
        val newId = placeDao.upsert(
            PlaceEntity(
                name = name,
                latitude = latitude,
                longitude = longitude,
                countryCode = resolvedCountry,
                countyCode = resolvedCounty,
                isCurrentLocation = true,
                sortOrder = 0,
            ),
        )
        if (existing.isNotEmpty()) {
            placeDao.updateSortOrders(listOf(newId) + existing.map { it.id })
        }
        return newId
    }

    suspend fun reorderPlaces(orderedIds: List<Long>) {
        placeDao.updateSortOrders(orderedIds)
    }

    suspend fun deleteById(placeId: Long) {
        placeDao.deleteById(placeId)
    }

    private fun enrichWithCounty(place: SavedPlace): SavedPlace {
        if (place.countyCode != null) return place
        val match = countyLocator.findCounty(
            latitude = place.latitude,
            longitude = place.longitude,
            countryCode = place.countryCode,
        ) ?: return place
        return place.copy(
            countyCode = match.nuts3Code,
            countryCode = place.countryCode ?: "RO",
        )
    }

    private fun SavedPlace.toEntity(): PlaceEntity = PlaceEntity(
        id = id,
        name = name,
        latitude = latitude,
        longitude = longitude,
        countryCode = countryCode,
        countyCode = countyCode,
        isCurrentLocation = isCurrentLocation,
        sortOrder = sortOrder,
    )
}
