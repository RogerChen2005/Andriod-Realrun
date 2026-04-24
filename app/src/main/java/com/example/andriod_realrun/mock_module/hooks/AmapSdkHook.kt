package com.example.andriod_realrun.mock_module.hooks

import android.util.Log
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class AmapSdkHook(
    private val canApplyMock: () -> Boolean,
    private val getCurrentLocation: () -> Pair<Double, Double>?,
    private val logAppliedIfNeeded: (String, Double, Double) -> Unit,
) : HookModule {
    companion object {
        private const val TAG = "LocationHook"
        private val AMAP_MODULE_LIST = setOf(
            "com.amap.api.location.AMapLocationClient",
            "net.crigh.cgsport.mysport_.AMAPLocationService_"
        )
    }

    @Volatile
    private var isAmapHookInstalled = false

    override fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        installLazyLoadWatcher(lpparam)
    }

    private fun installLazyLoadWatcher(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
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
                        if (isAmapHookInstalled || !AMAP_MODULE_LIST.contains(className)) return

                        Log.i(TAG, "Detected lazy loaded AMap class: $className, start hookAmapSdk")
                        tryInstallAmapHooks(lpparam)
                    }
                }
            )
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to install AMap lazy-load watcher", e)
        }
    }

    @Synchronized
    private fun tryInstallAmapHooks(lpparam: XC_LoadPackage.LoadPackageParam): Boolean {
        if (isAmapHookInstalled) return true
        val classLoader = lpparam.classLoader

        try {
            val aMapLocationListenerClass =
                XposedHelpers.findClass("com.amap.api.location.AMapLocationListener", classLoader)

            XposedHelpers.findAndHookMethod(
                "com.amap.api.location.AMapLocationClient",
                classLoader,
                "setLocationListener",
                aMapLocationListenerClass,
                object : XC_MethodHook() {
                    @Throws(Throwable::class)
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val listener = param.args[0] ?: return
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
                                    val aMapLocation = param2.args[0] ?: return
                                    val current = getCurrentLocation() ?: return
                                    XposedHelpers.callMethod(aMapLocation, "setLatitude", current.first)
                                    XposedHelpers.callMethod(aMapLocation, "setLongitude", current.second)
                                    XposedHelpers.callMethod(aMapLocation, "setAddress", "紫金港东操")
                                    logAppliedIfNeeded("AMap.onLocationChanged", current.first, current.second)
                                    Log.d(TAG, "Hook 高德 SDK 成功")
                                }
                            }
                        )
                    }
                }
            )

            isAmapHookInstalled = true
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to hook 高德 SDK", e)
            return false
        }

        return true
    }
}



