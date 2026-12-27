package io.github.chiciota.cirrus.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY sort_order ASC, id ASC")
    fun observePlaces(): Flow<List<PlaceEntity>>

    @Query("SELECT * FROM places ORDER BY sort_order ASC, id ASC")
    suspend fun getPlaces(): List<PlaceEntity>

    @Query("SELECT * FROM places WHERE id = :placeId LIMIT 1")
    suspend fun getById(placeId: Long): PlaceEntity?

    @Query("SELECT * FROM places WHERE is_current_location = 1 LIMIT 1")
    suspend fun getCurrentLocationPlace(): PlaceEntity?

    @Upsert
    suspend fun upsert(place: PlaceEntity): Long

    @Query("UPDATE places SET sort_order = :sortOrder WHERE id = :placeId")
    suspend fun updateSortOrder(placeId: Long, sortOrder: Int)

    @Transaction
    suspend fun updateSortOrders(orderedPlaceIds: List<Long>) {
        orderedPlaceIds.forEachIndexed { index, id ->
            updateSortOrder(placeId = id, sortOrder = index)
        }
    }

    @Query("DELETE FROM places WHERE id = :placeId")
    suspend fun deleteById(placeId: Long)
}
