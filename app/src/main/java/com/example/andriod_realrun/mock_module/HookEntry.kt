package com.example.andriod_realrun.mock_module

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.DeadObjectException
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.example.andriod_realrun.mock_module.model.LocationPoint
import com.example.andriod_realrun.mock_module.hooks.AmapSdkHook
import com.example.andriod_realrun.mock_module.hooks.ApplicationCreateHook
import com.example.andriod_realrun.mock_module.hooks.LocationManagerHook
import com.example.andriod_realrun.routes.RoutePosition
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.callbacks.XC_LoadPackage


class HookEntry : IXposedHookLoadPackage {
    companion object {
        private const val TAG = "LocationHook"
        private const val MODULE_PACKAGE = "com.example.andriod_realrun"
        private const val APPLY_LOG_INTERVAL_MS = 3000L
        private const val SKIP_LOG_INTERVAL_MS = 3000L
    }

    private var isMocking = false
    private val positionEngine = RoutePosition()
    private val applicationCreateHook = ApplicationCreateHook { context ->
        appContext = context
        Log.i(TAG, "Application.onCreate hooked, binding service for target=$boundTargetPackage")
        bindService(context)
    }
    private val locationManagerHook = LocationManagerHook(
        canApplyMock = ::canApplyMock,
        getCurrentLocation = ::getCurrentLocationSnapshot,
        logAppliedIfNeeded = ::logAppliedIfNeeded,
    )
    private val amapSdkHook = AmapSdkHook(
        canApplyMock = ::canApplyMock,
        getCurrentLocation = ::getCurrentLocationSnapshot,
        logAppliedIfNeeded = ::logAppliedIfNeeded,
    )

    private var locationService: ILocationService? = null
    private var appContext: Context? = null
    private var boundTargetPackage: String = ""
    private var lastApplyLogMillis = 0L
    private var lastSkipLogMillis = 0L
    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }
    private val updateListener = object : ILocationUpdateListener.Stub() {
        override fun onRouteUpdated(points: MutableList<LocationPoint>?) {
            Log.i(TAG, "onRouteUpdated callback: pointCount=${points?.size ?: 0}")
            SetRoute(points ?: emptyList())
            appContext?.let { updateNotification(it) }
        }

        override fun onMockingStatusChanged(mocking: Boolean) {
            Log.i(TAG, "onMockingStatusChanged callback: $mocking")
            isMocking = mocking
            if (isMocking) {
                syncMotionConfigFromService("mockStart")
                positionEngine.ResetTimeAnchor()
            }
            appContext?.let { updateNotification(it) }
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.i(TAG, "onServiceConnected: component=$name, binderNull=${service == null}")
            locationService = ILocationService.Stub.asInterface(service)
            try {
                isMocking = locationService?.isMocking() ?: false
                val initialRoute = locationService?.getRoute() ?: emptyList()
                SetRoute(initialRoute)
                Log.i(TAG, "Initial sync: isMocking=$isMocking, pointCount=${positionEngine.GetRoutePointCount()}")
                syncMotionConfigFromService("initialSync")
                if (isMocking) {
                    positionEngine.ResetTimeAnchor()
                }
                appContext?.let { updateNotification(it) }
                registerListenerWithRetry()
            } catch (e: Exception) {
                Log.e(TAG, "Error registering listener", e)
                scheduleRebind()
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

    private fun registerListenerWithRetry() {
        val service = locationService ?: return
        try {
            service.registerListener(updateListener)
            Log.i(TAG, "registerListener succeeded for target=$boundTargetPackage")
        } catch (e: DeadObjectException) {
            Log.e(TAG, "registerListener dead object, will rebind", e)
            locationService = null
            scheduleRebind()
        } catch (e: Exception) {
            Log.e(TAG, "registerListener failed, will rebind", e)
            locationService = null
            scheduleRebind()
        }
    }

    private fun scheduleRebind(delayMs: Long = 1000L) {
        val context = appContext ?: return
        mainHandler.postDelayed({
            if (locationService == null) {
                bindService(context)
            }
        }, delayMs)
    }

    // 1. Set route: input a List<LocationPoint>
    fun SetRoute(points: List<LocationPoint>) {
        positionEngine.SetRoute(points)
        Log.i(TAG, "Route updated: raw=${points.size}, valid=${positionEngine.GetRoutePointCount()}")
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

                val pointCount = positionEngine.GetRoutePointCount()
                val routeStatus = if (pointCount == 0) "No route" else "$pointCount pts"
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

        applicationCreateHook.install(lpparam)
        amapSdkHook.install(lpparam)
        locationManagerHook.install(lpparam)

        Log.i(TAG, "Hook installed for package=${lpparam.packageName}, process=${lpparam.processName}")
    }

    private fun getCurrentLocationSnapshot(): Pair<Double, Double>? {
        val location = positionEngine.GetCurrentLocation() ?: return null
        return location.lat to location.lng
    }

    private fun applyMotionConfig(
        velocityMetersPerSecond: Double,
        speedWaggleMetersPerSecond: Double,
        positionWaggleMeters: Double,
        source: String
    ) {
        positionEngine.SetVelocity(velocityMetersPerSecond, speedWaggleMetersPerSecond)
        positionEngine.SetPositionWaggle(positionWaggleMeters)
        Log.i(
            TAG,
            "Motion config applied from $source: velocity=$velocityMetersPerSecond, speedWaggle=$speedWaggleMetersPerSecond, positionWaggle=$positionWaggleMeters"
        )
    }

    private fun syncMotionConfigFromService(source: String) {
        try {
            val service = locationService ?: return
            val velocity = invokeDoubleGetter(service, "getVelocityMetersPerSecond", 5.0)
            val speedWaggle = invokeDoubleGetter(service, "getSpeedWaggleMetersPerSecond", 1.5)
            val positionWaggle = invokeDoubleGetter(service, "getPositionWaggleMeters", 1.0)
            applyMotionConfig(
                velocity,
                speedWaggle,
                positionWaggle,
                source
            )
        } catch (e: Exception) {
            Log.w(TAG, "syncMotionConfigFromService failed from $source, fallback to defaults", e)
            applyMotionConfig(5.0, 1.5, 1.0, "$source-fallback")
        }
    }

    private fun invokeDoubleGetter(service: ILocationService, methodName: String, fallback: Double): Double {
        return try {
            val method = service.javaClass.methods.firstOrNull {
                it.name == methodName && it.parameterTypes.isEmpty()
            } ?: return fallback
            (method.invoke(service) as? Number)?.toDouble() ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    private fun logAppliedIfNeeded(source: String, lat: Double, lng: Double) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastApplyLogMillis < APPLY_LOG_INTERVAL_MS) return
        lastApplyLogMillis = now
        Log.i(
            TAG,
            "Mock applied from $source: target=$boundTargetPackage, mocking=$isMocking, points=${positionEngine.GetRoutePointCount()}, lat=$lat, lng=$lng"
        )
    }

    private fun canApplyMock(): Boolean {
        if (!isMocking || !positionEngine.HasRoute()) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastSkipLogMillis >= SKIP_LOG_INTERVAL_MS) {
                lastSkipLogMillis = now
                Log.d(TAG, "Skip mock: mocking=$isMocking, points=${positionEngine.GetRoutePointCount()}, target=$boundTargetPackage")
            }
            return false
        }
        return true
    }
}
