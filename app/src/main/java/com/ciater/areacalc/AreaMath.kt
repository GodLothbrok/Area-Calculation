package com.ciater.areacalc

import kotlin.math.abs
import kotlin.math.cos

object AreaMath {
    private const val EARTH_RADIUS_METERS = 6378137.0

    /**
     * Menghitung luas poligon tertutup dalam meter persegi (m²)
     * menggunakan proyeksi Equirectangular lokal di sekitar titik awal.
     * Zero-allocation loop untuk efisiensi CPU & RAM.
     */
    fun calculatePolygonAreaSqMeters(points: List<GeoPointItem>): Double {
        val count = points.size
        if (count < 3) return 0.0

        val originLatRad = Math.toRadians(points[0].latitude)
        val originLonRad = Math.toRadians(points[0].longitude)
        val cosOriginLat = cos(originLatRad)

        var areaSum = 0.0

        for (i in 0 until count) {
            val p1 = points[i]
            val p2 = points[(i + 1) % count]

            val x1 = (Math.toRadians(p1.longitude) - originLonRad) * cosOriginLat * EARTH_RADIUS_METERS
            val y1 = (Math.toRadians(p1.latitude) - originLatRad) * EARTH_RADIUS_METERS

            val x2 = (Math.toRadians(p2.longitude) - originLonRad) * cosOriginLat * EARTH_RADIUS_METERS
            val y2 = (Math.toRadians(p2.latitude) - originLatRad) * EARTH_RADIUS_METERS

            areaSum += (x1 * y2) - (x2 * y1)
        }

        return abs(areaSum) * 0.5
    }
}
