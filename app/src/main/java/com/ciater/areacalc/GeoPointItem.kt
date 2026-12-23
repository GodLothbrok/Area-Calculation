package com.ciater.areacalc

data class GeoPointItem(
    val latitude: Double,
    val longitude: Double,
    val source: String // "GPS" atau "MAP"
)
