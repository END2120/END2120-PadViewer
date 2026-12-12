package dev.padviewer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import dev.padviewer.input.InputEngine
import dev.padviewer.shizuku.ShizukuBridge
import dev.padviewer.ui.MainScreen
import dev.padviewer.ui.PadViewerTheme

class MainActivity : ComponentActivity() {
    /** Re-read on resume, since the user grants it in system settings. */
    val canDrawOverlays = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PadViewerTheme {
                MainScreen(canDrawOverlays.value)
            }
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onStart() {
        super.onStart()
        InputEngine.acquire()
    }

    override fun onStop() {
        InputEngine.release()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        canDrawOverlays.value = android.provider.Settings.canDrawOverlays(this)
        ShizukuBridge.refresh()
    }

    // While this app is in front, controller input drives the preview directly
    // (that part works even without Shizuku).
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (InputEngine.onAppKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (InputEngine.onAppMotion(ev)) return true
        return super.dispatchGenericMotionEvent(ev)
    }
}
