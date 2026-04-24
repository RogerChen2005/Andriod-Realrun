package com.example.andriod_realrun.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.location.Location
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.util.Random


class LocationHook : IXposedHookLoadPackage {
    companion object {
        private const val TAG = "LocationHook"
        private const val MODULE_PACKAGE = "com.example.andriod_realrun"
        private val AMAP_MODULE_LIST = arrayOf(
            "com.amap.api.location.AMapLocationClient",
            "net.crigh.cgsport.mysport_.AMAPLocationService_"
        )
        private const val APPLY_LOG_INTERVAL_MS = 3000L
        private const val SKIP_LOG_INTERVAL_MS = 3000L
    }

    private var isMocking = false
    private var locationPoints: List<LocationPoint> = emptyList()
    
    private var currentSegmentIndex = 0
    private var distanceInSegment = 0.0
    private var currentLat = 0.0
    private var currentLng = 0.0
    private var lastUpdateMillis = 0L
    private val random = Random()
    private var currentSpeed = 5.0 // m/s, approx 18 km/h
    private var targetSpeed = 5.0
    private var lastSpeedUpdateMillis = 0L

    private var locationService: ILocationService? = null
    private var appContext: Context? = null
    private var boundTargetPackage: String = ""
    private var lastApplyLogMillis = 0L
    private var lastSkipLogMillis = 0L
    @Volatile
    private var isAmapHooked = false
    private val updateListener = object : ILocationUpdateListener.Stub() {
        override fun onRouteUpdated(points: MutableList<LocationPoint>?) {
            Log.i(TAG, "onRouteUpdated callback: pointCount=${points?.size ?: 0}")
            setRoute(points ?: emptyList())
            appContext?.let { updateNotification(it) }
        }

        override fun onMockingStatusChanged(mocking: Boolean) {
            Log.i(TAG, "onMockingStatusChanged callback: $mocking")
            isMocking = mocking
            if (isMocking) {
                lastUpdateMillis = SystemClock.elapsedRealtime()
            }
            appContext?.let { updateNotification(it) }
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.i(TAG, "onServiceConnected: component=$name, binderNull=${service == null}")
            locationService = ILocationService.Stub.asInterface(service)
            try {
                locationService?.registerListener(updateListener)
                // Initial sync
                isMocking = locationService?.isMocking() ?: false
                locationPoints = locationService?.getRoute() ?: emptyList()
                Log.i(TAG, "Initial sync: isMocking=$isMocking, pointCount=${locationPoints.size}")
                if (locationPoints.isNotEmpty()) {
                    currentLat = locationPoints[0].lat.toDouble()
                    currentLng = locationPoints[0].lng.toDouble()
                }
                appContext?.let { updateNotification(it) }
            } catch (e: Exception) {
                Log.e(TAG, "Error registering listener", e)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.w(TAG, "onServiceDisconnected: component=$name")
            locationService = null
        }
    }

    private fun bindService(context: Context) {
        if (locationService != null) {
            Log.d(TAG, "bindService skipped: service already connected, target=$boundTargetPackage")
            return
        }

        try {
            val intent = Intent("com.example.andriod_realrun.LOCATION_SERVICE")
            intent.setPackage(MODULE_PACKAGE)
            val bindResult = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            Log.i(TAG, "Binding to LocationService: host=${context.packageName}, target=$boundTargetPackage, result=$bindResult")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to bind service", e)
        }
    }

    // 1. Set route: input a List<LocationPoint>
    fun setRoute(points: List<LocationPoint>) {
        val validPoints = points.filterIndexed { index, point ->
            val lat = point.lat.toDoubleOrNull()
            val lng = point.lng.toDoubleOrNull()
            val isValid = lat != null && lng != null
            if (!isValid) {
                Log.w(TAG, "Invalid point dropped at index=$index: lat='${point.lat}', lng='${point.lng}'")
            }
            isValid
        }

        locationPoints = validPoints
        currentSegmentIndex = 0
        distanceInSegment = 0.0
        if (validPoints.isNotEmpty()) {
            currentLat = validPoints[0].lat.toDouble()
            currentLng = validPoints[0].lng.toDouble()
        }
        lastUpdateMillis = SystemClock.elapsedRealtime()
        lastSpeedUpdateMillis = lastUpdateMillis
        currentSpeed = 5.0
        targetSpeed = 5.0
        Log.i(TAG, "Route updated: raw=${points.size}, valid=${validPoints.size}")
    }

    private fun updateNotification(context: Context) {
        try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = "location_mocking_channel"
            val notificationId = 1001

            if (isMocking) {
                val channel = NotificationChannel(channelId, "Location Mocking Status", NotificationManager.IMPORTANCE_LOW)
                notificationManager.createNotificationChannel(channel)

                val builder = Notification.Builder(context, channelId)

                val routeStatus = if (locationPoints.isEmpty()) "No route" else "${locationPoints.size} pts"
                val notification = builder
                    .setContentTitle("Location Mocking Active")
                    .setContentText("Mocking in ${context.packageName} ($routeStatus)")
                    .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                    .setOngoing(true)
                    .build()

                notificationManager.notify(notificationId, notification)
            } else {
                notificationManager.cancel(notificationId)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update notification: ${e.message}")
        }
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        Log.d(TAG, "handleLoadPackage: package=${lpparam.packageName}, process=${lpparam.processName}")
        if (lpparam.packageName == MODULE_PACKAGE) {
            Log.d(TAG, "Skip module self package: ${lpparam.packageName}")
            return
        }
        if (lpparam.packageName == "android" || lpparam.packageName.startsWith("com.android.")) {
            return
        }

        boundTargetPackage = lpparam.packageName

        try {
            // Hook Application.onCreate to get Context and bind service
            XposedHelpers.findAndHookMethod(
                "android.app.Application",
                lpparam.classLoader,
                "onCreate",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val context = param.thisObject as? Context
                        if (context == null) {
                            Log.w(TAG, "Application.onCreate hooked but context is null, target=$boundTargetPackage")
                            return
                        }
                        appContext = context.applicationContext
                        Log.i(TAG, "Application.onCreate hooked, binding service for target=$boundTargetPackage")
                        bindService(appContext!!)
                    }
                }
            )
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to hook Application.onCreate for ${lpparam.packageName}", e)
        }

        XposedHelpers.findAndHookMethod(
            ClassLoader::class.java,
            "loadClass",
            String::class.java,
            Boolean::class.javaPrimitiveType,
            object : XC_MethodHook() {
                @Throws(Throwable::class)
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (param.hasThrowable()) return
                    val clazz = param.result as? Class<*> ?: return
                    val className = clazz.name
                    if (!isAmapHooked && AMAP_MODULE_LIST.contains(className)) {
                        isAmapHooked = true
                        Log.i(TAG, "Detected lazy loaded AMap class: $className, start hookAmapSdk")
                        try {
                            hookAmapSdk(lpparam)
                        } catch (e: Throwable) {
                            isAmapHooked = false
                            Log.e(TAG, "hookAmapSdk failed after lazy load: $className", e)
                        }
                    }
                }
            })

        hookLocationManager(lpparam)

        Log.i(TAG, "Hook installed for package=${lpparam.packageName}, process=${lpparam.processName}")
    }

    @Synchronized
    private fun updateMockLocation() {
        if (!isMocking || locationPoints.isEmpty()) return

        val now = SystemClock.elapsedRealtime()
        if (lastUpdateMillis == 0L) {
            lastUpdateMillis = now
            if (locationPoints.isNotEmpty()) {
                currentLat = locationPoints[0].lat.toDoubleOrNull() ?: 0.0
                currentLng = locationPoints[0].lng.toDoubleOrNull() ?: 0.0
            }
            return
        }

        val elapsedMillis = now - lastUpdateMillis
        if (elapsedMillis < 20) return // Update at most every 20ms

        val deltaTime = elapsedMillis / 1000.0
        lastUpdateMillis = now

        // Velocity waggle logic
        if (now - lastSpeedUpdateMillis > 3000) {
            targetSpeed = 5.0 + (random.nextDouble() - 0.5) * 3.0 // 3.5 to 6.5 m/s
            lastSpeedUpdateMillis = now
        }
        
        val speedStep = (targetSpeed - currentSpeed) * deltaTime * 0.5
        currentSpeed += speedStep
        val instantaneousSpeed = currentSpeed + (random.nextDouble() - 0.5) * 0.5

        var distanceToMove = instantaneousSpeed * deltaTime

        if (locationPoints.size < 2) {
            currentLat = locationPoints[0].lat.toDoubleOrNull() ?: currentLat
            currentLng = locationPoints[0].lng.toDoubleOrNull() ?: currentLng
            return
        }

        // Move along the path
        while (distanceToMove > 0) {
            val p1 = locationPoints[currentSegmentIndex]
            val nextIndex = (currentSegmentIndex + 1) % locationPoints.size
            val p2 = locationPoints[nextIndex]

            val results = FloatArray(1)
            Location.distanceBetween(
                p1.lat.toDoubleOrNull() ?: currentLat, p1.lng.toDoubleOrNull() ?: currentLng,
                p2.lat.toDoubleOrNull() ?: currentLat, p2.lng.toDoubleOrNull() ?: currentLng,
                results
            )
            val segmentDistance = results[0].toDouble()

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

        // Interpolate current position
        val p1 = locationPoints[currentSegmentIndex]
        val p2 = locationPoints[(currentSegmentIndex + 1) % locationPoints.size]
        val results = FloatArray(1)
        Location.distanceBetween(
            p1.lat.toDoubleOrNull() ?: currentLat, p1.lng.toDoubleOrNull() ?: currentLng,
            p2.lat.toDoubleOrNull() ?: currentLat, p2.lng.toDoubleOrNull() ?: currentLng,
            results
        )
        val segmentDistance = results[0].toDouble()

        if (segmentDistance > 0.1) {
            val fraction = distanceInSegment / segmentDistance
            val p1Lat = p1.lat.toDoubleOrNull() ?: currentLat
            val p1Lng = p1.lng.toDoubleOrNull() ?: currentLng
            val p2Lat = p2.lat.toDoubleOrNull() ?: currentLat
            val p2Lng = p2.lng.toDoubleOrNull() ?: currentLng
            currentLat = p1Lat + (p2Lat - p1Lat) * fraction
            currentLng = p1Lng + (p2Lng - p1Lng) * fraction
        } else {
            currentLat = p1.lat.toDoubleOrNull() ?: currentLat
            currentLng = p1.lng.toDoubleOrNull() ?: currentLng
        }
    }

    private fun logAppliedIfNeeded(source: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastApplyLogMillis < APPLY_LOG_INTERVAL_MS) return
        lastApplyLogMillis = now
        Log.i(
            TAG,
            "Mock applied from $source: target=$boundTargetPackage, mocking=$isMocking, points=${locationPoints.size}, lat=$currentLat, lng=$currentLng"
        )
    }

    private fun canApplyMock(): Boolean {
        if (!isMocking || locationPoints.isEmpty()) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastSkipLogMillis >= SKIP_LOG_INTERVAL_MS) {
                lastSkipLogMillis = now
                Log.d(TAG, "Skip mock: mocking=$isMocking, points=${locationPoints.size}, target=$boundTargetPackage")
            }
            return false
        }
        return true
    }

    private fun hookLocationManager(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            // Hook Location.getLatitude()
            XposedHelpers.findAndHookMethod(Location::class.java, "getLatitude", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (isMocking && locationPoints.isNotEmpty()) {
                        try {
                            updateMockLocation()
                            param.result = currentLat
                            logAppliedIfNeeded("getLatitude")
                        } catch (e: Throwable) {
                            Log.e(TAG, "Error overriding getLatitude, target=$boundTargetPackage", e)
                        }
                    }
                }
            })
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to hook Location.getLatitude for ${lpparam.packageName}", e)
        }

        try {
            // Hook Location.getLongitude()
            XposedHelpers.findAndHookMethod(Location::class.java, "getLongitude", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (isMocking && locationPoints.isNotEmpty()) {
                        try {
                            updateMockLocation()
                            param.result = currentLng
                            logAppliedIfNeeded("getLongitude")
                        } catch (e: Throwable) {
                            Log.e(TAG, "Error overriding getLongitude, target=$boundTargetPackage", e)
                        }
                    }
                }
            })
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to hook Location.getLongitude for ${lpparam.packageName}", e)
        }

        try {
            // Hook LocationManager.getLastKnownLocation
            XposedHelpers.findAndHookMethod(
                "android.location.LocationManager",
                lpparam.classLoader,
                "getLastKnownLocation",
                String::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (isMocking && locationPoints.isNotEmpty()) {
                            try {
                                updateMockLocation()
                                val location = param.result as? Location ?: Location("gps")
                                location.latitude = currentLat
                                location.longitude = currentLng
                                location.time = System.currentTimeMillis()
                                location.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                                param.result = location
                                logAppliedIfNeeded("getLastKnownLocation")
                            } catch (e: Throwable) {
                                Log.e(TAG, "Error overriding getLastKnownLocation, target=$boundTargetPackage", e)
                            }
                        }
                    }
                }
            )
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to hook LocationManager.getLastKnownLocation for ${lpparam.packageName}", e)
        }
    }

    private fun hookAmapSdk(lpparam: XC_LoadPackage.LoadPackageParam) {
        val classLoader = lpparam.classLoader

        try {
            // Hook 高德定位监听器的接口回调
            val aMapLocationListenerClass =
                XposedHelpers.findClass("com.amap.api.location.AMapLocationListener", classLoader)


            // 因为 AMapLocationListener 是接口，通常我们需要 Hook 它的实现类，
            // 但如果找不到实现类，可以直接 Hook AMapLocationClient 的 setLocationListener 方法来动态获取监听器实例
            XposedHelpers.findAndHookMethod(
                "com.amap.api.location.AMapLocationClient",
                classLoader,
                "setLocationListener",
                aMapLocationListenerClass,
                object : XC_MethodHook() {
                    @Throws(Throwable::class)
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val listener = param.args[0] // 获取传入的监听器实例
                        if (listener != null) {
                            // 动态 Hook 这个监听器实例的 onLocationChanged 方法
                            XposedHelpers.findAndHookMethod(
                                listener.javaClass,
                                "onLocationChanged",
                                XposedHelpers.findClass(
                                    "com.amap.api.location.AMapLocation",
                                    classLoader
                                ),
                                object : XC_MethodHook() {
                                    @Throws(Throwable::class)
                                    override fun beforeHookedMethod(param2: MethodHookParam) {
                                        if (!canApplyMock()) return
                                        val aMapLocation = param2.args[0]
                                        if (aMapLocation != null) {
                                            updateMockLocation()
                                            // 修改高德 Location 对象的经纬度
                                            XposedHelpers.callMethod(
                                                aMapLocation,
                                                "setLatitude",
                                                currentLat
                                            ) // 替换为目标纬度
                                            XposedHelpers.callMethod(
                                                aMapLocation,
                                                "setLongitude",
                                                currentLng
                                            ) // 替换为目标经度
                                            XposedHelpers.callMethod(
                                                aMapLocation,
                                                "setAddress",
                                                "紫金港东操"
                                            )
                                            Log.d(TAG, "Hook 高德 SDK 成功")
                                        }
                                    }
                                })
                        }
                    }
                })
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to hook 高德 SDK", e)
        }
    }
}
