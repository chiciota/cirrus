package io.github.chiciota.cirrus.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.chiciota.cirrus.data.local.dao.AlertFeedDao
import io.github.chiciota.cirrus.data.local.dao.ForecastDao
import io.github.chiciota.cirrus.data.local.dao.PlaceDao
import io.github.chiciota.cirrus.data.local.entity.AlertFeedEntity
import io.github.chiciota.cirrus.data.local.entity.ForecastEntity
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity

@Database(
    entities = [
        PlaceEntity::class,
        ForecastEntity::class,
        AlertFeedEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class CirrusDatabase : RoomDatabase() {
    abstract fun placeDao(): PlaceDao
    abstract fun forecastDao(): ForecastDao
    abstract fun alertFeedDao(): AlertFeedDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `forecasts` (
                        `place_id` INTEGER NOT NULL,
                        `model` TEXT NOT NULL,
                        `fetched_at_epoch_millis` INTEGER NOT NULL,
                        `timezone` TEXT NOT NULL,
                        `utc_offset_seconds` INTEGER NOT NULL,
                        `payload_json` TEXT NOT NULL,
                        PRIMARY KEY(`place_id`),
                        FOREIGN KEY(`place_id`) REFERENCES `places`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `alert_feeds` (
                        `country_code` TEXT NOT NULL,
                        `fetched_at_epoch_millis` INTEGER,
                        `last_attempt_failed` INTEGER NOT NULL,
                        `payload_json` TEXT NOT NULL,
                        PRIMARY KEY(`country_code`)
                    )
                    """.trimIndent(),
                )
            }
        }
    }
}
