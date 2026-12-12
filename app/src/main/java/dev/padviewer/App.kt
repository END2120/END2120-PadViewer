package dev.padviewer

import android.app.Application
import dev.padviewer.input.InputEngine
import dev.padviewer.shizuku.ShizukuBridge

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Settings.init(this)
        InputEngine.init(this)
        ShizukuBridge.init(this)
    }
}
