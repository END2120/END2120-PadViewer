package dev.padviewer.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.padviewer.BuildConfig
import dev.padviewer.IInputService
import rikka.shizuku.Shizuku

/** Watches Shizuku and keeps InputUserService (running as shell) connected. */
object ShizukuBridge {
    const val PACKAGE = "moe.shizuku.privileged.api"
    private const val REQUEST_CODE = 4127

    enum class State { NOT_INSTALLED, NOT_RUNNING, TOO_OLD, NO_PERMISSION, CONNECTING, READY }

    var state by mutableStateOf(State.NOT_RUNNING)
        private set
    @Volatile
    var service: IInputService? = null
        private set
    var lastError by mutableStateOf<String?>(null)
        private set

    /** Called on the main thread whenever the service connects or goes away. */
    var onChanged: (() -> Unit)? = null

    private var appContext: Context? = null
    private var binding = false
    private val main = Handler(Looper.getMainLooper())

    // Bump when InputUserService changes, so Shizuku doesn't reuse an old process.
    private const val SERVICE_REVISION = 1

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(appContext!!.packageName, InputUserService::class.java.name))
            .daemon(false)
            .processNameSuffix("input")
            .debuggable(false)
            .version(BuildConfig.VERSION_CODE * 100 + SERVICE_REVISION)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            main.post {
                binding = false
                if (binder != null && binder.pingBinder()) {
                    service = IInputService.Stub.asInterface(binder)
                    lastError = null
                    state = State.READY
                    onChanged?.invoke()
                } else {
                    lastError = "サービスの起動に失敗しました"
                    refresh()
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            main.post {
                binding = false
                service = null
                refresh()
                onChanged?.invoke()
            }
        }
    }

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        Shizuku.addBinderReceivedListenerSticky { main.post { refresh() } }
        Shizuku.addBinderDeadListener {
            main.post {
                service = null
                binding = false
                refresh()
                onChanged?.invoke()
            }
        }
        Shizuku.addRequestPermissionResultListener { requestCode, _ ->
            if (requestCode == REQUEST_CODE) main.post { refresh() }
        }
        refresh()
    }

    fun refresh() {
        val ctx = appContext ?: return
        state = try {
            when {
                !Shizuku.pingBinder() -> {
                    service = null
                    if (isInstalled(ctx)) State.NOT_RUNNING else State.NOT_INSTALLED
                }
                Shizuku.isPreV11() -> State.TOO_OLD
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> State.NO_PERMISSION
                service?.asBinder()?.pingBinder() == true -> State.READY
                else -> {
                    service = null
                    bind()
                    State.CONNECTING
                }
            }
        } catch (e: Exception) {
            lastError = e.message ?: e.toString()
            State.NOT_RUNNING
        }
    }

    private fun bind() {
        if (binding) return
        binding = true
        try {
            Shizuku.bindUserService(args, connection)
        } catch (e: Exception) {
            binding = false
            lastError = "サービスを起動できませんでした: ${e.message ?: e}"
        }
    }

    fun requestPermission() {
        try {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) Shizuku.requestPermission(REQUEST_CODE)
        } catch (e: Exception) {
            lastError = e.message ?: e.toString()
        }
    }

    fun isInstalled(ctx: Context): Boolean =
        try {
            ctx.packageManager.getPackageInfo(PACKAGE, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }

    fun identity(): String =
        try {
            when (Shizuku.getUid()) {
                0 -> "root"
                2000 -> "shell"
                else -> "uid ${Shizuku.getUid()}"
            }
        } catch (e: Exception) {
            "?"
        }
}
