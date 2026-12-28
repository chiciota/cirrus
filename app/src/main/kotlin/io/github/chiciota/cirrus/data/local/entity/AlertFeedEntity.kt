package io.github.chiciota.cirrus.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Last known official warnings of one country, kept when a later refresh fails. */
@Entity(tableName = "alert_feeds")
data class AlertFeedEntity(
    @PrimaryKey
    @ColumnInfo(name = "country_code")
    val countryCode: String,
    /** Last successful download, or `null` when none has succeeded yet. */
    @ColumnInfo(name = "fetched_at_epoch_millis")
    val fetchedAtEpochMillis: Long?,
    @ColumnInfo(name = "last_attempt_failed")
    val lastAttemptFailed: Boolean,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
)
