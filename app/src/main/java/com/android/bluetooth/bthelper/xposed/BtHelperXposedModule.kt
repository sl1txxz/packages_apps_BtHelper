package com.android.bluetooth.bthelper.xposed

import android.util.Log
import com.android.bluetooth.bthelper.Constants
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Modern libxposed API 101+ entry point registered in META-INF/xposed/java_init.list.
 */
class BtHelperXposedModule : XposedModule() {
    override fun onModuleLoaded(param: ModuleLoadedParam) {
        log(Log.INFO, Constants.TAG, "BtHelperXposedModule loaded in process: ${param.processName}")
    }

    override fun onPackageLoaded(param: PackageLoadedParam) {
        when (param.packageName) {
            Constants.PKG_SETTINGS -> {
                log(Log.INFO, Constants.TAG, "Installing Settings hooks for ${param.packageName}")
                SettingsHooks.install(this, param.defaultClassLoader)
            }
            Constants.PKG_BLUETOOTH, Constants.PKG_GOOGLE_BLUETOOTH -> {
                log(Log.INFO, Constants.TAG, "Installing Bluetooth hooks for ${param.packageName}")
                BluetoothHooks.install(this, param.defaultClassLoader)
            }
        }
    }
}
