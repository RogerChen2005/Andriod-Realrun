package com.example.andriod_realrun.mock_module.hooks

import de.robv.android.xposed.callbacks.XC_LoadPackage

interface HookModule {
    fun install(lpparam: XC_LoadPackage.LoadPackageParam)
}

