package io.github.chiciota.cirrus.data.repository

import io.github.chiciota.cirrus.data.local.dao.PlaceDao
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
}
