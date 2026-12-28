package io.github.chiciota.cirrus.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.github.chiciota.cirrus.data.local.entity.AlertFeedEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertFeedDao {
    @Query("SELECT * FROM alert_feeds WHERE country_code = :countryCode LIMIT 1")
    fun observe(countryCode: String): Flow<AlertFeedEntity?>

    @Query("SELECT * FROM alert_feeds WHERE country_code = :countryCode LIMIT 1")
    suspend fun get(countryCode: String): AlertFeedEntity?

    @Upsert
    suspend fun upsert(feed: AlertFeedEntity)
}
