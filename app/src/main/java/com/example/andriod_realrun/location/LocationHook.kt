package com.example.andriod_realrun.location

import android.location.Location
import android.os.Build
import android.os.SystemClock
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class LocationHook : IXposedHookLoadPackage {

    private val jsonPoints = """[{"lng":"120.08924827182199","lat":"30.31154394753664"},{"lng":"120.08924827182199","lat":"30.31154394753664"}]"""
    private var currentIndex = 0
    private val locationPoints: List<LocationPoint> by lazy {
        val type = object : TypeToken<List<LocationPoint>>() {}.type
        Gson().fromJson(jsonPoints, type)
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName == "com.example.andriod_realrun") return

        XposedBridge.log("Hooking location for: ${lpparam.packageName}")

        // Hook Location.getLatitude()
        XposedHelpers.findAndHookMethod(
            Location::class.java,
            "getLatitude",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val point = getNextPoint()
                    param.result = point.lat.toDouble()
                }
            }
        )

        // Hook Location.getLongitude()
        XposedHelpers.findAndHookMethod(
            Location::class.java,
            "getLongitude",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val point = getNextPoint()
                    param.result = point.lng.toDouble()
                }
            }
        )
        
        // Hook LocationManager.getLastKnownLocation
        XposedHelpers.findAndHookMethod(
            "android.location.LocationManager",
            lpparam.classLoader,
            "getLastKnownLocation",
            String::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val location = param.result as? Location ?: Location("gps")
                    val point = getNextPoint()
                    location.latitude = point.lat.toDouble()
                    location.longitude = point.lng.toDouble()
                    location.time = System.currentTimeMillis()
                    location.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                    param.result = location
                }
            }
        )
    }

    private fun getNextPoint(): LocationPoint {
        if (locationPoints.isEmpty()) return LocationPoint("0.0", "0.0")
        val point = locationPoints[currentIndex]
        currentIndex = (currentIndex + 1) % locationPoints.size
        return point
    }
}
