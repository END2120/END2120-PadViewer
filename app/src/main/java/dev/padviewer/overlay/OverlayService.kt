package dev.padviewer.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.padviewer.MainActivity
import dev.padviewer.R
import dev.padviewer.Settings
import dev.padviewer.input.InputEngine
import dev.padviewer.render.Skin
import kotlin.math.abs
import kotlin.math.roundToInt

/** Foreground service that owns the floating controller window. */
class OverlayService : Service() {
    companion object {
        const val ACTION_STOP = "dev.padviewer.STOP"
        const val ACTION_TOGGLE_LOCK = "dev.padviewer.TOGGLE_LOCK"
        const val ACTION_TOGGLE_HIDE = "dev.padviewer.TOGGLE_HIDE"
        private const val CHANNEL = "overlay"
        private const val NOTIFICATION_ID = 1

        /** 1000 skin units are this many dp at 100 %. */
        const val BASE_WIDTH_DP = 300f

        var running by mutableStateOf(false)
            private set

        fun start(context: Context) {
            context.startForegroundService(Intent(context, OverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }

        /** The display mode closest to [hz] at the current resolution, or 0. */
        fun pickMode(display: Display?, hz: Int): Int {
            val d = display ?: return 0
            val cur = d.mode
            val modes = d.supportedModes.filter {
                it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight
            }
            if (modes.isEmpty()) return 0
            val best = if (hz <= 0) modes.maxBy { it.refreshRate }
            else modes.minBy { abs(it.refreshRate - hz) }
            return best.modeId
        }

        fun maxRefresh(display: Display?): Int =
            display?.supportedModes?.maxOfOrNull { it.refreshRate }?.roundToInt() ?: 60
    }

    private lateinit var wm: WindowManager
    private var frame: OverlayFrame? = null
    private var pad: PadView? = null
    private var params: WindowManager.LayoutParams? = null
    private var hidden = false
    private val onSettings: () -> Unit = { applyWindow() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WindowManager::class.java)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_LOCK -> Settings.locked = !Settings.locked
            ACTION_TOGGLE_HIDE -> {
                hidden = !hidden
                frame?.visibility = if (hidden) android.view.View.GONE else android.view.View.VISIBLE
            }
        }
        startInForeground()
        if (frame == null) {
            if (!android.provider.Settings.canDrawOverlays(this)) {
                stopSelf()
                return START_NOT_STICKY
            }
            addOverlay()
        }
        updateNotification()
        return START_STICKY
    }

    override fun onDestroy() {
        Settings.removeListener(onSettings)
        frame?.let { runCatching { wm.removeView(it) } }
        frame = null
        pad = null
        if (running) InputEngine.release()
        running = false
        super.onDestroy()
    }

    private fun startInForeground() {
        val n = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, n)
        }
    }

    private fun sizePx(): Pair<Int, Int> {
        val dm = resources.displayMetrics
        val w = (BASE_WIDTH_DP * dm.density * Settings.scale).roundToInt().coerceAtLeast(80)
        return w to (w * Skin.H / Skin.W).roundToInt()
    }

    private fun addOverlay() {
        val (w, h) = sizePx()
        val lp = WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.title = "PadViewer"
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        place(lp)
        params = lp

        val p = PadView(this, live = true)
        val f = OverlayFrame(this)
        f.addView(p, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        pad = p
        frame = f
        applyFlags(lp)
        wm.addView(f, lp)
        p.requestRate(targetHz().toFloat())
        Settings.addListener(onSettings)
        if (!running) InputEngine.acquire()
        running = true
    }

    private fun currentDisplay(): Display? =
        pad?.display ?: getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)

    /** Saved position, or centred near the top if none (or after "reset"). */
    private fun place(lp: WindowManager.LayoutParams) {
        val dm = resources.displayMetrics
        if (Settings.posX < 0 || Settings.posY < 0) {
            lp.x = ((dm.widthPixels - lp.width) / 2).coerceAtLeast(0)
            lp.y = (dm.heightPixels * 0.06f).roundToInt()
        } else {
            lp.x = Settings.posX
            lp.y = Settings.posY
        }
    }

    private fun targetHz(): Int {
        val want = Settings.refreshHz
        val max = maxRefresh(currentDisplay())
        return if (want <= 0) max else minOf(want, max)
    }

    private fun applyFlags(lp: WindowManager.LayoutParams) {
        val locked = Settings.locked
        lp.flags = if (locked) lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        lp.alpha = Settings.opacity.coerceIn(0.1f, 1f)
        val hz = targetHz()
        lp.preferredRefreshRate = hz.toFloat()
        // Pin the display mode only when asking for more than 60 Hz; for 60 Hz just vote,
        // so a game that runs at 120 Hz isn't dragged down by the overlay.
        lp.preferredDisplayModeId = if (hz > 60) pickMode(currentDisplay(), hz) else 0
        frame?.editing = !locked
    }

    private fun applyWindow() {
        val f = frame ?: return
        val lp = params ?: return
        val (w, h) = sizePx()
        lp.width = w
        lp.height = h
        if (frame?.dragging != true) place(lp)
        applyFlags(lp)
        runCatching { wm.updateViewLayout(f, lp) }
        pad?.requestRate(targetHz().toFloat())
        updateNotification()
    }

    // ------------------------------------------------------------------ notification

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, getString(R.string.channel_overlay), NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
    }

    private fun action(action: String, req: Int): PendingIntent =
        PendingIntent.getService(this, req, Intent(this, OverlayService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val locked = Settings.locked
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_pad)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(if (locked) R.string.notif_locked else R.string.notif_unlocked))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null as Icon?,
                getString(if (locked) R.string.action_unlock else R.string.action_lock),
                action(ACTION_TOGGLE_LOCK, 1)).build())
            .addAction(Notification.Action.Builder(null as Icon?,
                getString(if (hidden) R.string.action_show else R.string.action_hide),
                action(ACTION_TOGGLE_HIDE, 2)).build())
            .addAction(Notification.Action.Builder(null as Icon?, getString(R.string.action_stop),
                action(ACTION_STOP, 3)).build())
            .build()
    }

    private fun updateNotification() {
        if (frame == null) return
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
    }

    // ------------------------------------------------------------------ move / resize

    /** Hosts the PadView; when unlocked, drag moves the window and pinch resizes it. */
    @SuppressLint("ViewConstructor")
    inner class OverlayFrame(context: Context) : FrameLayout(context) {
        var editing = false
            set(v) {
                field = v
                setWillNotDraw(!v)
                invalidate()
            }
        private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f * resources.displayMetrics.density
            color = 0xCCFFFFFF.toInt()
            pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
        }
        private var downRawX = 0f
        private var downRawY = 0f
        private var startX = 0
        private var startY = 0
        private var scaling = false
        var dragging = false
            private set

        private val scaler = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                scaling = true
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                Settings.scale = (Settings.scale * detector.scaleFactor).coerceIn(0.3f, 2.5f)
                return true
            }
        })

        override fun dispatchDraw(canvas: Canvas) {
            super.dispatchDraw(canvas)
            if (editing) {
                val inset = outline.strokeWidth
                canvas.drawRoundRect(inset, inset, width - inset, height - inset, 24f, 24f, outline)
            }
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = editing

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(ev: MotionEvent): Boolean {
            if (!editing) return false
            val lp = params ?: return false
            scaler.onTouchEvent(ev)
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    scaling = false
                    dragging = true
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    startX = lp.x
                    startY = lp.y
                }
                MotionEvent.ACTION_MOVE -> if (!scaling && ev.pointerCount == 1) {
                    lp.x = startX + (ev.rawX - downRawX).roundToInt()
                    lp.y = startY + (ev.rawY - downRawY).roundToInt()
                    runCatching { wm.updateViewLayout(this, lp) }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragging = false
                    scaling = false
                    Settings.posX = lp.x.coerceAtLeast(0)
                    Settings.posY = lp.y.coerceAtLeast(0)
                }
            }
            return true
        }
    }
}
