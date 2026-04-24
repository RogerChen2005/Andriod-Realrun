package com.example.andriod_realrun.mock_module

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.RemoteCallbackList
import android.util.Log
import android.os.Binder.getCallingUid
import com.example.andriod_realrun.mock_module.model.LocationPoint

class LocationService : Service() {
    companion object {
        private const val TAG = "LocationService"
        private const val DEFAULT_VELOCITY_MPS = 5.0
        private const val DEFAULT_SPEED_WAGGLE_MPS = 1.5
        private const val DEFAULT_POSITION_WAGGLE_METERS = 1.0
    }

    private var _isMocking = false
    private var routePoints: List<LocationPoint> = emptyList()
    private var _velocityMetersPerSecond: Double = DEFAULT_VELOCITY_MPS
    private var _speedWaggleMetersPerSecond: Double = DEFAULT_SPEED_WAGGLE_MPS
    private var _positionWaggleMeters: Double = DEFAULT_POSITION_WAGGLE_METERS
    private val listeners = RemoteCallbackList<ILocationUpdateListener>()

    private val binder = object : ILocationService.Stub() {
        override fun setRoute(points: MutableList<LocationPoint>?) {
            val callingUid = getCallingUid()
            routePoints = points ?: emptyList()
            Log.i(TAG, "setRoute called: callerUid=$callingUid, pointCount=${routePoints.size}")
            notifyRouteUpdated(routePoints)
        }

        override fun startMocking() {
            val callingUid = getCallingUid()
            _isMocking = true
            Log.i(TAG, "startMocking called: callerUid=$callingUid, state=$_isMocking")
            notifyMockingStatusChanged(true)
        }

        override fun stopMocking() {
            val callingUid = getCallingUid()
            _isMocking = false
            Log.i(TAG, "stopMocking called: callerUid=$callingUid, state=$_isMocking")
            notifyMockingStatusChanged(false)
        }

        override fun setMotionConfig(
            velocityMetersPerSecond: Double,
            speedWaggleMetersPerSecond: Double,
            positionWaggleMeters: Double
        ) {
            val callingUid = getCallingUid()
            _velocityMetersPerSecond = velocityMetersPerSecond.coerceAtLeast(0.0)
            _speedWaggleMetersPerSecond = speedWaggleMetersPerSecond.coerceAtLeast(0.0)
            _positionWaggleMeters = positionWaggleMeters.coerceAtLeast(0.0)
            Log.i(
                TAG,
                "setMotionConfig called: callerUid=$callingUid, velocity=$_velocityMetersPerSecond, speedWaggle=$_speedWaggleMetersPerSecond, positionWaggle=$_positionWaggleMeters"
            )
        }

        override fun isMocking(): Boolean {
            val callingUid = getCallingUid()
            Log.d(TAG, "isMocking called: callerUid=$callingUid, state=$_isMocking")
            return _isMocking
        }

        override fun getRoute(): MutableList<LocationPoint> {
            val callingUid = getCallingUid()
            Log.d(TAG, "getRoute called: callerUid=$callingUid, pointCount=${routePoints.size}")
            return routePoints.toMutableList()
        }

        override fun getVelocityMetersPerSecond(): Double = _velocityMetersPerSecond

        override fun getSpeedWaggleMetersPerSecond(): Double = _speedWaggleMetersPerSecond

        override fun getPositionWaggleMeters(): Double = _positionWaggleMeters

        override fun registerListener(listener: ILocationUpdateListener?) {
            if (listener != null) {
                val callingUid = getCallingUid()
                listeners.register(listener)
                Log.i(TAG, "registerListener called: callerUid=$callingUid")
            } else {
                Log.w(TAG, "registerListener called with null listener")
            }
        }

        override fun unregisterListener(listener: ILocationUpdateListener?) {
            if (listener != null) {
                val callingUid = getCallingUid()
                listeners.unregister(listener)
                Log.i(TAG, "unregisterListener called: callerUid=$callingUid")
            } else {
                Log.w(TAG, "unregisterListener called with null listener")
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder {
        Log.i(TAG, "onBind: action=${intent?.action}, package=${intent?.`package`}")
        return binder
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "onCreate")
    }

    override fun onDestroy() {
        super.onDestroy()
        listeners.kill()
        Log.i(TAG, "onDestroy")
    }

    private fun notifyRouteUpdated(points: List<LocationPoint>) {
        val n = listeners.beginBroadcast()
        Log.d(TAG, "notifyRouteUpdated: listeners=$n, pointCount=${points.size}")
        for (i in 0 until n) {
            try {
                listeners.getBroadcastItem(i).onRouteUpdated(points)
            } catch (e: Exception) {
                Log.e(TAG, "Error notifying route update", e)
            }
        }
        listeners.finishBroadcast()
    }

    private fun notifyMockingStatusChanged(mocking: Boolean) {
        val n = listeners.beginBroadcast()
        Log.d(TAG, "notifyMockingStatusChanged: listeners=$n, mocking=$mocking")
        for (i in 0 until n) {
            try {
                listeners.getBroadcastItem(i).onMockingStatusChanged(mocking)
            } catch (e: Exception) {
                Log.e(TAG, "Error notifying mocking status", e)
            }
        }
        listeners.finishBroadcast()
    }

}
