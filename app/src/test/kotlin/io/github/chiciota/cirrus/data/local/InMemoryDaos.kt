package io.github.chiciota.cirrus.data.local

import io.github.chiciota.cirrus.data.local.dao.ForecastDao
import io.github.chiciota.cirrus.data.local.dao.PlaceDao
import io.github.chiciota.cirrus.data.local.entity.ForecastEntity
import io.github.chiciota.cirrus.data.local.entity.ForecastMetadata
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakePlaceDao : PlaceDao {
    private val places = MutableStateFlow<List<PlaceEntity>>(emptyList())

    override fun observePlaces(): Flow<List<PlaceEntity>> = places
    override suspend fun getPlaces(): List<PlaceEntity> = places.value
    override suspend fun getById(placeId: Long): PlaceEntity? =
        places.value.firstOrNull { it.id == placeId }

    override suspend fun getCurrentLocationPlace(): PlaceEntity? =
        places.value.firstOrNull { it.isCurrentLocation }

    override suspend fun upsert(place: PlaceEntity): Long {
        val assigned = if (place.id == 0L) place.copy(id = (places.value.size + 1).toLong()) else place
        places.value = (places.value.filterNot { it.id == assigned.id } + assigned)
            .sortedBy { it.sortOrder }
        return assigned.id
    }

    override suspend fun updateSortOrder(placeId: Long, sortOrder: Int) {
        places.value = places.value.map {
            if (it.id == placeId) it.copy(sortOrder = sortOrder) else it
        }.sortedBy { it.sortOrder }
    }

    override suspend fun deleteById(placeId: Long) {
        places.value = places.value.filterNot { it.id == placeId }
    }
}

class FakeForecastDao : ForecastDao {
    private val store = MutableStateFlow<Map<Long, ForecastEntity>>(emptyMap())

    override fun observeForecast(placeId: Long): Flow<ForecastEntity?> =
        store.map { it[placeId] }

    override fun observeAllForecasts(): Flow<List<ForecastEntity>> =
        store.map { it.values.toList() }

    override fun observeMetadata(): Flow<List<ForecastMetadata>> = store.map { forecasts ->
        forecasts.values.map { ForecastMetadata(it.placeId, it.model, it.fetchedAtEpochMillis) }
    }

    override suspend fun getMetadata(placeId: Long): ForecastMetadata? =
        store.value[placeId]?.let {
            ForecastMetadata(it.placeId, it.model, it.fetchedAtEpochMillis)
        }

    override suspend fun upsert(forecast: ForecastEntity) {
        store.value = store.value + (forecast.placeId to forecast)
    }

    override suspend fun deleteForPlace(placeId: Long) {
        store.value = store.value - placeId
    }
}
