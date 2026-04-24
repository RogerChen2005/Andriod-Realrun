package com.example.andriod_realrun.routes.utils

object GeoCoordConverter {
    private const val PI = 3.1415926535897932384626
    private const val AXIS = 6378245.0
    private const val EE = 0.00669342162296594323

    /**
     * WGS84(GPS) -> GCJ-02(中国测绘/高德/腾讯常用坐标)
     */
    @JvmStatic
    fun wgs84ToGcj02(lat: Double, lng: Double): com.example.andriod_realrun.routes.Coordinates {
        if (!isValidCoordinate(lat, lng) || !isInChina(lat, lng)) {
            return com.example.andriod_realrun.routes.Coordinates(lat, lng)
        }

        val dLat = transformLat(lng - 105.0, lat - 35.0)
        val dLng = transformLng(lng - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * PI
        var magic = kotlin.math.sin(radLat)
        magic = 1 - EE * magic * magic
        val sqrtMagic = kotlin.math.sqrt(magic)
        val mgLat = lat + (dLat * 180.0) / ((AXIS * (1 - EE)) / (magic * sqrtMagic) * PI)
        val mgLng = lng + (dLng * 180.0) / (AXIS / sqrtMagic * kotlin.math.cos(radLat) * PI)
        return com.example.andriod_realrun.routes.Coordinates(mgLat, mgLng)
    }

    @JvmStatic
    fun wgs84ToGcj02(coord: com.example.andriod_realrun.routes.Coordinates): com.example.andriod_realrun.routes.Coordinates {
        return wgs84ToGcj02(coord.lat, coord.lng)
    }

    @JvmStatic
    fun isInChina(lat: Double, lng: Double): Boolean {
        return lng in 72.004..137.8347 && lat in 0.8293..55.8271
    }

    @JvmStatic
    fun isValidCoordinate(lat: Double, lng: Double): Boolean {
        return lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0
    }

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * kotlin.math.sqrt(kotlin.math.abs(x))
        ret += (20.0 * kotlin.math.sin(6.0 * x * PI) + 20.0 * kotlin.math.sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * kotlin.math.sin(y * PI) + 40.0 * kotlin.math.sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * kotlin.math.sin(y / 12.0 * PI) + 320.0 * kotlin.math.sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLng(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * kotlin.math.sqrt(kotlin.math.abs(x))
        ret += (20.0 * kotlin.math.sin(6.0 * x * PI) + 20.0 * kotlin.math.sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * kotlin.math.sin(x * PI) + 40.0 * kotlin.math.sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * kotlin.math.sin(x / 12.0 * PI) + 300.0 * kotlin.math.sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}

