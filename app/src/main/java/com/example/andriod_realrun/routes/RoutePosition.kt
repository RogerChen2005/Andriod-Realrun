package com.example.andriod_realrun.routes

import android.location.Location
import android.os.SystemClock
import com.example.andriod_realrun.mock_module.model.LocationPoint
import com.example.andriod_realrun.routes.utils.GeoCoordConverter.wgs84ToGcj02
import java.util.Random

class RoutePosition {
    private data class RouteNode(val lat: Double, val lng: Double)

    private var routeNodes: List<RouteNode> = emptyList()
    private var currentSegmentIndex = 0
    private var distanceInSegment = 0.0
    private var currentLat = 0.0
    private var currentLng = 0.0
    private var lastUpdateMillis = 0L

    private val random = Random()
    private var baseSpeed = 5.0
    private var speedWaggle = 1.5
    private var currentSpeed = 5.0
    private var targetSpeed = 5.0
    private var lastSpeedUpdateMillis = 0L
    private var positionWaggleMeters = 1.0

    @Synchronized
    fun SetRoute(points: List<LocationPoint>) {
        routeNodes = points.mapNotNull { toRouteNode(it) }
        currentSegmentIndex = 0
        distanceInSegment = 0.0

        if (routeNodes.isNotEmpty()) {
            currentLat = routeNodes[0].lat
            currentLng = routeNodes[0].lng
        }

        val now = SystemClock.elapsedRealtime()
        lastUpdateMillis = now
        lastSpeedUpdateMillis = now
        currentSpeed = baseSpeed
        targetSpeed = baseSpeed
    }

    @Synchronized
    fun SetVelocity(speedMetersPerSecond: Double, waggleMetersPerSecond: Double = speedWaggle) {
        baseSpeed = speedMetersPerSecond.coerceAtLeast(0.0)
        speedWaggle = waggleMetersPerSecond.coerceAtLeast(0.0)
        currentSpeed = baseSpeed
        targetSpeed = baseSpeed
        lastSpeedUpdateMillis = SystemClock.elapsedRealtime()
    }

    @Synchronized
    fun SetPositionWaggle(waggleMeters: Double) {
        positionWaggleMeters = waggleMeters.coerceAtLeast(0.0)
    }

    @Synchronized
    fun GetCurrentLocation(): Coordinates? {
        if (routeNodes.isEmpty()) return null
        updateByNow(SystemClock.elapsedRealtime())
        val waggle = applyPositionWaggle(Coordinates(currentLat, currentLng))
        return waggle
    }

    @Synchronized
    fun GetRoutePointCount(): Int = routeNodes.size

    @Synchronized
    fun HasRoute(): Boolean = routeNodes.isNotEmpty()

    @Synchronized
    fun ResetTimeAnchor() {
        val now = SystemClock.elapsedRealtime()
        lastUpdateMillis = now
        lastSpeedUpdateMillis = now
    }

    private fun toRouteNode(point: LocationPoint): RouteNode? {
        val lat = point.lat.toDoubleOrNull() ?: return null
        val lng = point.lng.toDoubleOrNull() ?: return null
        return RouteNode(lat, lng)
    }

    private fun updateByNow(now: Long) {
        if (routeNodes.isEmpty()) return

        if (lastUpdateMillis == 0L) {
            lastUpdateMillis = now
            currentLat = routeNodes[0].lat
            currentLng = routeNodes[0].lng
            return
        }

        val elapsedMillis = now - lastUpdateMillis
        if (elapsedMillis < 20L) return

        val deltaTime = elapsedMillis / 1000.0
        lastUpdateMillis = now

        if (now - lastSpeedUpdateMillis > 3000L) {
            targetSpeed = (baseSpeed + (random.nextDouble() - 0.5) * (speedWaggle * 2.0)).coerceAtLeast(0.0)
            lastSpeedUpdateMillis = now
        }

        val speedStep = (targetSpeed - currentSpeed) * deltaTime * 0.5
        currentSpeed += speedStep
        val instantaneousSpeed = (currentSpeed + (random.nextDouble() - 0.5) * 0.5).coerceAtLeast(0.0)

        var distanceToMove = instantaneousSpeed * deltaTime

        if (routeNodes.size < 2) {
            currentLat = routeNodes[0].lat
            currentLng = routeNodes[0].lng
            return
        }

        while (distanceToMove > 0.0) {
            val p1 = routeNodes[currentSegmentIndex]
            val nextIndex = (currentSegmentIndex + 1) % routeNodes.size
            val p2 = routeNodes[nextIndex]

            val segmentDistance = distanceBetween(p1, p2)

            if (segmentDistance < 0.1) {
                currentSegmentIndex = nextIndex
                distanceInSegment = 0.0
                if (currentSegmentIndex == 0) break
                continue
            }

            val remainingInSegment = segmentDistance - distanceInSegment
            if (distanceToMove < remainingInSegment) {
                distanceInSegment += distanceToMove
                distanceToMove = 0.0
            } else {
                distanceToMove -= remainingInSegment
                distanceInSegment = 0.0
                currentSegmentIndex = nextIndex
                if (currentSegmentIndex == 0) break
            }
        }

        val p1 = routeNodes[currentSegmentIndex]
        val p2 = routeNodes[(currentSegmentIndex + 1) % routeNodes.size]
        val segmentDistance = distanceBetween(p1, p2)

        if (segmentDistance > 0.1) {
            val fraction = distanceInSegment / segmentDistance
            currentLat = p1.lat + (p2.lat - p1.lat) * fraction
            currentLng = p1.lng + (p2.lng - p1.lng) * fraction
        } else {
            currentLat = p1.lat
            currentLng = p1.lng
        }
    }

    private fun distanceBetween(p1: RouteNode, p2: RouteNode): Double {
        val results = FloatArray(1)
        Location.distanceBetween(p1.lat, p1.lng, p2.lat, p2.lng, results)
        return results[0].toDouble()
    }

    private fun applyPositionWaggle(coord: Coordinates): Coordinates {
        if (positionWaggleMeters <= 0.0) {
            return Coordinates(coord.lat, coord.lng)
        }

        val angle = random.nextDouble() * 2.0 * Math.PI
        val radius = random.nextDouble() * positionWaggleMeters
        val offsetEastMeters = kotlin.math.cos(angle) * radius
        val offsetNorthMeters = kotlin.math.sin(angle) * radius

        val dLat = offsetNorthMeters / 111320.0
        val cosLat = kotlin.math.cos(Math.toRadians(coord.lat)).coerceAtLeast(1e-6)
        val dLng = offsetEastMeters / (111320.0 * cosLat)

        return Coordinates(coord.lat + dLat, coord.lng + dLng)
    }

    private fun applyCoordConverter(coord: Coordinates): Coordinates {
        return wgs84ToGcj02(coord)
    }
}