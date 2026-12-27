package io.github.chiciota.cirrus.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "forecasts",
    foreignKeys = [
        ForeignKey(
            entity = PlaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["place_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ForecastEntity(
    @PrimaryKey
    @ColumnInfo(name = "place_id")
    val placeId: Long,
    @ColumnInfo(name = "model")
    val model: String,
    @ColumnInfo(name = "fetched_at_epoch_millis")
    val fetchedAtEpochMillis: Long,
    @ColumnInfo(name = "timezone")
    val timezone: String,
    @ColumnInfo(name = "utc_offset_seconds")
    val utcOffsetSeconds: Int,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
)

data class ForecastMetadata(
    @ColumnInfo(name = "place_id")
    val placeId: Long,
    @ColumnInfo(name = "model")
    val model: String,
    @ColumnInfo(name = "fetched_at_epoch_millis")
    val fetchedAtEpochMillis: Long,
)
