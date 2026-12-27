package io.github.chiciota.cirrus.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import io.github.chiciota.cirrus.domain.model.SavedPlace

@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    @ColumnInfo(name = "country_code")
    val countryCode: String? = null,
    @ColumnInfo(name = "county_code")
    val countyCode: String? = null,
    @ColumnInfo(name = "is_current_location")
    val isCurrentLocation: Boolean = false,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
) {
    fun toDomain(): SavedPlace = SavedPlace(
        id = id,
        name = name,
        latitude = latitude,
        longitude = longitude,
        countryCode = countryCode,
        countyCode = countyCode,
        isCurrentLocation = isCurrentLocation,
        sortOrder = sortOrder,
    )
}
