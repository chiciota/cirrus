package io.github.chiciota.cirrus.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import io.github.chiciota.cirrus.data.local.dao.PlaceDao
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity

@Database(
    entities = [PlaceEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class CirrusDatabase : RoomDatabase() {
    abstract fun placeDao(): PlaceDao
}
