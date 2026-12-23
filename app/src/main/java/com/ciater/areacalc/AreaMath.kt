package com.ciater.areacalc

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object AreaMath {
    private const val EARTH_RADIUS_METERS = 6378137.0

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

    /**
     * Menghitung jarak Haversine antar dua koordinat dalam meter.
     */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat * 0.5) * sin(dLat * 0.5) +
                cos(rLat1) * cos(rLat2) * sin(dLon * 0.5) * sin(dLon * 0.5)
        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Menghitung keliling total (meter). Jika 2 titik: jarak garis tunggal.
     * Jika >= 3 titik: keliling poligon tertutup.
     */
    fun calculatePerimeterMeters(points: List<GeoPointItem>): Double {
        val count = points.size
        if (count < 2) return 0.0
        if (count == 2) {
            return distanceMeters(
                points[0].latitude, points[0].longitude,
                points[1].latitude, points[1].longitude
            )
        }
        var total = 0.0
        for (i in 0 until count) {
            val p1 = points[i]
            val p2 = points[(i + 1) % count]
            total += distanceMeters(p1.latitude, p1.longitude, p2.latitude, p2.longitude)
        }
        return total
    }
}
