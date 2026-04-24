package com.example.andriod_realrun.routes

import android.annotation.SuppressLint
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.andriod_realrun.mock_module.ILocationUpdateListener
import com.example.andriod_realrun.mock_module.ILocationService
import com.example.andriod_realrun.mock_module.model.LocationPoint
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class RouteViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        private const val TAG = "RouteViewModel"
        private const val DEFAULT_VELOCITY_MPS = 5.0
        private const val DEFAULT_SPEED_WAGGLE_MPS = 1.5
        private const val DEFAULT_POSITION_WAGGLE_METERS = 1.0
    }

    @SuppressLint("StaticFieldLeak")
    private val context = application.applicationContext
    private val gson = Gson()
    private val routesDir = File(context.filesDir, "routes").apply { if (!exists()) mkdirs() }
    private val motionConfigFile = File(context.filesDir, "motion_config.json")

    private data class MotionConfig(
        val velocityMetersPerSecond: Double,
        val speedWaggleMetersPerSecond: Double,
        val positionWaggleMeters: Double,
    )

    private val _routes = MutableStateFlow<List<RouteFile>>(emptyList())
    val routes: StateFlow<List<RouteFile>> = _routes

    private val _selectedRouteFile = MutableStateFlow<RouteFile?>(null)
    val selectedRouteFile: StateFlow<RouteFile?> = _selectedRouteFile

    private val _isMocking = MutableStateFlow(false)
    val isMocking: StateFlow<Boolean> = _isMocking

    private val _velocityMetersPerSecond = MutableStateFlow(DEFAULT_VELOCITY_MPS)
    val velocityMetersPerSecond: StateFlow<Double> = _velocityMetersPerSecond

    private val _speedWaggleMetersPerSecond = MutableStateFlow(DEFAULT_SPEED_WAGGLE_MPS)
    val speedWaggleMetersPerSecond: StateFlow<Double> = _speedWaggleMetersPerSecond

    private val _positionWaggleMeters = MutableStateFlow(DEFAULT_POSITION_WAGGLE_METERS)
    val positionWaggleMeters: StateFlow<Double> = _positionWaggleMeters

    private var locationService: ILocationService? = null
    private var isServiceBound = false
    private val locationUpdateListener = object : ILocationUpdateListener.Stub() {
        override fun onRouteUpdated(points: MutableList<LocationPoint>?) {
            Log.i(TAG, "Service callback onRouteUpdated: pointCount=${points?.size ?: 0}")
        }

        override fun onMockingStatusChanged(isMocking: Boolean) {
            Log.i(TAG, "Service callback onMockingStatusChanged: $isMocking")
            _isMocking.value = isMocking
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.i(TAG, "onServiceConnected: component=$name, binderNull=${service == null}")
            locationService = ILocationService.Stub.asInterface(service)
            try {
                locationService?.registerListener(locationUpdateListener)
                _isMocking.value = locationService?.isMocking() ?: false
                Log.i(TAG, "Initial service sync finished: isMocking=${_isMocking.value}")
            } catch (e: RemoteException) {
                Log.e(TAG, "Failed to register listener or sync initial state", e)
                _isMocking.value = false
            }
            isServiceBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.w(TAG, "onServiceDisconnected: component=$name")
            locationService = null
            isServiceBound = false
            _isMocking.value = false
        }
    }

    init {
        loadMotionConfigFromFile()
        loadRoutes()
        bindLocationService()
    }

    private fun bindLocationService() {
        val intent = Intent("com.example.andriod_realrun.LOCATION_SERVICE")
        intent.setPackage(context.packageName)
        val bindResult = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        Log.i(TAG, "bindLocationService: package=${context.packageName}, result=$bindResult")
    }

    override fun onCleared() {
        super.onCleared()
        try {
            locationService?.unregisterListener(locationUpdateListener)
        } catch (e: Exception) {
            Log.w(TAG, "unregisterListener failed during onCleared", e)
        }

        if (isServiceBound) {
            try {
                context.unbindService(serviceConnection)
                Log.i(TAG, "Service unbound in onCleared")
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "unbindService called without active binding", e)
            } finally {
                isServiceBound = false
            }
        }
    }

    fun loadRoutes() {
        viewModelScope.launch {
            val loadedRoutes = withContext(Dispatchers.IO) {
                routesDir.listFiles { file -> file.extension == "json" }
                    ?.mapNotNull { file ->
                        try {
                            val content = file.readText()
                            val route = gson.fromJson(content, Route::class.java)
                            RouteFile(file.name, route)
                        } catch (e: Exception) {
                            Log.w(TAG, "loadRoutes skipped invalid file: ${file.name}", e)
                            null
                        }
                    } ?: emptyList()
            }
            _routes.value = loadedRoutes
            Log.i(TAG, "loadRoutes finished: routeCount=${loadedRoutes.size}")
        }
    }

    fun addRoute(uri: Uri) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        val content = inputStream.bufferedReader().use { it.readText() }
                        val route = gson.fromJson(content, Route::class.java)
                        
                        val fileName = "${UUID.randomUUID()}.json"
                        val destFile = File(routesDir, fileName)
                        destFile.writeText(content)
                        Log.i(TAG, "addRoute success: route=${route.name}, points=${route.points.size}, file=$fileName")

                        loadRoutes()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "addRoute failed: uri=$uri", e)
                }
            }
        }
    }

    fun deleteRoute(routeFile: RouteFile) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val file = File(routesDir, routeFile.fileName)
                if (file.exists()) {
                    file.delete()
                    Log.i(TAG, "deleteRoute success: file=${routeFile.fileName}")
                    loadRoutes()
                } else {
                    Log.w(TAG, "deleteRoute skipped, file not found: file=${routeFile.fileName}")
                }
            }
        }
    }

    fun selectRoute(routeFile: RouteFile) {
        _selectedRouteFile.value = routeFile
        Log.i(TAG, "selectRoute: name=${routeFile.route.name}, points=${routeFile.route.points.size}")
    }

    fun updateVelocityMetersPerSecond(value: Double) {
        _velocityMetersPerSecond.value = value.coerceAtLeast(0.0)
        saveMotionConfigToFile()
    }

    fun updateSpeedWaggleMetersPerSecond(value: Double) {
        _speedWaggleMetersPerSecond.value = value.coerceAtLeast(0.0)
        saveMotionConfigToFile()
    }

    fun updatePositionWaggleMeters(value: Double) {
        _positionWaggleMeters.value = value.coerceAtLeast(0.0)
        saveMotionConfigToFile()
    }

    fun toggleMocking() {
        Log.i(
            TAG,
            "toggleMocking: current=${_isMocking.value}, selected=${_selectedRouteFile.value?.route?.name}, serviceReady=${locationService != null}"
        )
        if (_isMocking.value) {
            stopMocking()
        } else {
            startMocking()
        }
    }

    private fun startMocking() {
        val routeFile = _selectedRouteFile.value ?: return
        val service = locationService

        if (service == null) {
            Log.w(TAG, "startMocking ignored: service is not connected")
            return
        }

        try {
            Log.i(TAG, "startMocking: route=${routeFile.route.name}, points=${routeFile.route.points.size}")
            // One-way push from app to backend on each start.
            service.setMotionConfig(
                _velocityMetersPerSecond.value,
                _speedWaggleMetersPerSecond.value,
                _positionWaggleMeters.value
            )
            service.setRoute(routeFile.route.points.toMutableList())
            service.startMocking()
            _isMocking.value = service.isMocking()
            Log.i(TAG, "startMocking done: serviceState=${_isMocking.value}")
        } catch (e: Exception) {
            Log.e(TAG, "startMocking failed", e)
        }
    }

    private fun stopMocking() {
        val service = locationService
        if (service == null) {
            Log.w(TAG, "stopMocking ignored: service is not connected")
            return
        }

        try {
            Log.i(TAG, "stopMocking: request sent")
            service.stopMocking()
            _isMocking.value = service.isMocking()
            Log.i(TAG, "stopMocking done: serviceState=${_isMocking.value}")
        } catch (e: Exception) {
            Log.e(TAG, "stopMocking failed", e)
        }
    }

    private fun loadMotionConfigFromFile() {
        val defaultConfig = MotionConfig(
            velocityMetersPerSecond = DEFAULT_VELOCITY_MPS,
            speedWaggleMetersPerSecond = DEFAULT_SPEED_WAGGLE_MPS,
            positionWaggleMeters = DEFAULT_POSITION_WAGGLE_METERS,
        )

        val config = try {
            if (!motionConfigFile.exists()) {
                saveMotionConfigToFile(defaultConfig)
                defaultConfig
            } else {
                val parsed = gson.fromJson(motionConfigFile.readText(), MotionConfig::class.java)
                if (parsed == null) defaultConfig else parsed
            }
        } catch (e: Exception) {
            Log.w(TAG, "loadMotionConfigFromFile failed, using defaults", e)
            defaultConfig
        }

        _velocityMetersPerSecond.value = config.velocityMetersPerSecond.coerceAtLeast(0.0)
        _speedWaggleMetersPerSecond.value = config.speedWaggleMetersPerSecond.coerceAtLeast(0.0)
        _positionWaggleMeters.value = config.positionWaggleMeters.coerceAtLeast(0.0)
    }

    private fun saveMotionConfigToFile() {
        saveMotionConfigToFile(
            MotionConfig(
                velocityMetersPerSecond = _velocityMetersPerSecond.value,
                speedWaggleMetersPerSecond = _speedWaggleMetersPerSecond.value,
                positionWaggleMeters = _positionWaggleMeters.value,
            )
        )
    }

    private fun saveMotionConfigToFile(config: MotionConfig) {
        try {
            motionConfigFile.writeText(gson.toJson(config))
        } catch (e: Exception) {
            Log.e(TAG, "saveMotionConfigToFile failed", e)
        }
    }
}
