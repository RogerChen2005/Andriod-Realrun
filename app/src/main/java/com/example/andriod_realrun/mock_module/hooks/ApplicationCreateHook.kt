package com.example.andriod_realrun.mock_module.hooks

import android.content.Context
import android.util.Log
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class ApplicationCreateHook(
    private val onApplicationContextReady: (Context) -> Unit,
) : HookModule {
    companion object {
        private const val TAG = "LocationHook"
    }

    override fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            XposedHelpers.findAndHookMethod(
                "android.app.Application",
                lpparam.classLoader,
                "onCreate",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val context = param.thisObject as? Context
                        if (context == null) {
                            Log.w(TAG, "Application.onCreate hooked but context is null")
                            return
                        }
                        onApplicationContextReady(context.applicationContext)
                    }
                }
            )
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to hook Application.onCreate for ${lpparam.packageName}", e)
        }
    }
}


