package com.example.andriod_realrun.routes

import com.example.andriod_realrun.location.LocationPoint

data class Route(
    val name: String,
    val points: List<LocationPoint>
)

data class RouteFile(
    val fileName: String,
    val route: Route
)
