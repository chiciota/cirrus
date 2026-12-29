package io.github.chiciota.cirrus.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.github.chiciota.cirrus.data.local.entity.ForecastEntity
import io.github.chiciota.cirrus.data.local.entity.ForecastMetadata
import kotlinx.coroutines.flow.Flow

@Dao
interface ForecastDao {
    @Query("SELECT * FROM forecasts WHERE place_id = :placeId LIMIT 1")
    fun observeForecast(placeId: Long): Flow<ForecastEntity?>

    @Query("SELECT * FROM forecasts")
    fun observeAllForecasts(): Flow<List<ForecastEntity>>

    /** Tells when a forecast changed without reading the whole payload. */
    @Query("SELECT place_id, model, fetched_at_epoch_millis FROM forecasts")
    fun observeMetadata(): Flow<List<ForecastMetadata>>

    @Query(
        "SELECT place_id, model, fetched_at_epoch_millis FROM forecasts WHERE place_id = :placeId LIMIT 1",
    )
    suspend fun getMetadata(placeId: Long): ForecastMetadata?

    @Upsert
    suspend fun upsert(forecast: ForecastEntity)

    @Query("DELETE FROM forecasts WHERE place_id = :placeId")
    suspend fun deleteForPlace(placeId: Long)
}
