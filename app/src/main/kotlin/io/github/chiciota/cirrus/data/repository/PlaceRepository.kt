package io.github.chiciota.cirrus.data.repository

import io.github.chiciota.cirrus.data.local.dao.PlaceDao
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity
import io.github.chiciota.cirrus.domain.model.SavedPlace
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class PlaceRepository @Inject constructor(
    private val placeDao: PlaceDao,
) {
    fun observePlaces(): Flow<List<SavedPlace>> =
        placeDao.observePlaces().map { entities -> entities.map { it.toDomain() } }

    suspend fun getPlaces(): List<SavedPlace> =
        placeDao.getPlaces().map { it.toDomain() }

    suspend fun getById(placeId: Long): SavedPlace? =
        placeDao.getById(placeId)?.toDomain()

    suspend fun upsert(place: SavedPlace): Long =
        placeDao.upsert(
            PlaceEntity(
                id = place.id,
                name = place.name,
                latitude = place.latitude,
                longitude = place.longitude,
                countryCode = place.countryCode,
                countyCode = place.countyCode,
                isCurrentLocation = place.isCurrentLocation,
                sortOrder = place.sortOrder,
            ),
        )

    suspend fun deleteById(placeId: Long) {
        placeDao.deleteById(placeId)
    }
}
