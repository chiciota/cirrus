package io.github.chiciota.cirrus.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY sort_order ASC, id ASC")
    fun observePlaces(): Flow<List<PlaceEntity>>

    @Upsert
    suspend fun upsert(place: PlaceEntity): Long
}
