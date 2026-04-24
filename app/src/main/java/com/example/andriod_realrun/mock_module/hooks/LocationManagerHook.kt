package com.example.andriod_realrun.mock_module.hooks

import android.location.Location
import android.os.SystemClock
import android.util.Log
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class LocationManagerHook(
    private val canApplyMock: () -> Boolean,
    private val getCurrentLocation: () -> Pair<Double, Double>?,
    private val logAppliedIfNeeded: (String, Double, Double) -> Unit,
) : HookModule {
    companion object {
        private const val TAG = "LocationHook"
    }

    override fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            XposedHelpers.findAndHookMethod(Location::class.java, "getLatitude", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!canApplyMock()) return
                    try {
                        val current = getCurrentLocation() ?: return
                        param.result = current.first
                        logAppliedIfNeeded("getLatitude", current.first, current.second)
                    } catch (e: Throwable) {
                        Log.e(TAG, "Error overriding getLatitude, target=${lpparam.packageName}", e)
                    }
                }
            })
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to hook Location.getLatitude for ${lpparam.packageName}", e)
        }

        try {
            XposedHelpers.findAndHookMethod(Location::class.java, "getLongitude", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!canApplyMock()) return
                    try {
                        val current = getCurrentLocation() ?: return
                        param.result = current.second
                        logAppliedIfNeeded("getLongitude", current.first, current.second)
                    } catch (e: Throwable) {
                        Log.e(TAG, "Error overriding getLongitude, target=${lpparam.packageName}", e)
                    }
                }
            })
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to hook Location.getLongitude for ${lpparam.packageName}", e)
        }

        try {
            XposedHelpers.findAndHookMethod(
                "android.location.LocationManager",
                lpparam.classLoader,
                "getLastKnownLocation",
                String::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!canApplyMock()) return
                        try {
                            val current = getCurrentLocation() ?: return
                            val location = param.result as? Location ?: Location("gps")
                            location.latitude = current.first
                            location.longitude = current.second
                            location.time = System.currentTimeMillis()
                            location.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                            param.result = location
                            logAppliedIfNeeded("getLastKnownLocation", current.first, current.second)
                        } catch (e: Throwable) {
                            Log.e(TAG, "Error overriding getLastKnownLocation, target=${lpparam.packageName}", e)
                        }
                    }
                }
            )
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to hook LocationManager.getLastKnownLocation for ${lpparam.packageName}", e)
        }
    }
}


