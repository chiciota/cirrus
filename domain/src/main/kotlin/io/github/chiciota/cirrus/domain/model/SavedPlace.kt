package io.github.chiciota.cirrus.domain.model

data class SavedPlace(
    val id: Long = 0L,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val countryCode: String? = null,
    val countyCode: String? = null,
    val isCurrentLocation: Boolean = false,
    val sortOrder: Int = 0,
)
