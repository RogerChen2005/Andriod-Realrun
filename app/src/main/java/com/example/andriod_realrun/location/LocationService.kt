package com.example.andriod_realrun.location

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.RemoteCallbackList
import android.util.Log

class LocationService : Service() {
    companion object {
        private const val TAG = "LocationService"
    }

    private var _isMocking = false
    private var routePoints: List<LocationPoint> = emptyList()
    private val listeners = RemoteCallbackList<ILocationUpdateListener>()

    private val binder = object : ILocationService.Stub() {
        override fun setRoute(points: MutableList<LocationPoint>?) {
            routePoints = points ?: emptyList()
            Log.i(TAG, "setRoute called: callerUid=${Binder.getCallingUid()}, pointCount=${routePoints.size}")
            notifyRouteUpdated(routePoints)
        }

        override fun startMocking() {
            _isMocking = true
            Log.i(TAG, "startMocking called: callerUid=${Binder.getCallingUid()}, state=$_isMocking")
            notifyMockingStatusChanged(true)
        }

        override fun stopMocking() {
            _isMocking = false
            Log.i(TAG, "stopMocking called: callerUid=${Binder.getCallingUid()}, state=$_isMocking")
            notifyMockingStatusChanged(false)
        }

        override fun isMocking(): Boolean {
            Log.d(TAG, "isMocking called: callerUid=${Binder.getCallingUid()}, state=$_isMocking")
            return _isMocking
        }

        override fun getRoute(): MutableList<LocationPoint> {
            Log.d(TAG, "getRoute called: callerUid=${Binder.getCallingUid()}, pointCount=${routePoints.size}")
            return routePoints.toMutableList()
        }

        override fun registerListener(listener: ILocationUpdateListener?) {
            if (listener != null) {
                listeners.register(listener)
                Log.i(TAG, "registerListener called: callerUid=${Binder.getCallingUid()}")
                // Send current state to the new listener
                try {
                    listener.onMockingStatusChanged(isMocking)
                    listener.onRouteUpdated(routePoints)
                } catch (e: Exception) {
                    Log.e(TAG, "Error initial notify", e)
                }
            } else {
                Log.w(TAG, "registerListener called with null listener")
            }
        }

        override fun unregisterListener(listener: ILocationUpdateListener?) {
            if (listener != null) {
                listeners.unregister(listener)
                Log.i(TAG, "unregisterListener called: callerUid=${Binder.getCallingUid()}")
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
