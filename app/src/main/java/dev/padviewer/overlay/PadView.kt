package dev.padviewer.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.os.SystemClock
import android.view.View
import dev.padviewer.Settings
import dev.padviewer.input.InputEngine
import dev.padviewer.render.AndroidGfx
import dev.padviewer.render.PadState
import dev.padviewer.render.Skin
import dev.padviewer.render.SkinStyle
import dev.padviewer.render.Skins

/**
 * Draws one controller. With [live] it follows [InputEngine] and redraws on the next
 * vsync after any input change (postInvalidateOnAnimation), so it renders at the
 * display's refresh rate while you play and costs nothing while idle.
 */
class PadView(context: Context, private val live: Boolean = true) : View(context) {
    private var skinId = ""
    private var skin: Skin = Skins.create("xbox")
    private val style = SkinStyle()
    private val gfx = AndroidGfx()
    private val snap = PadState()

    /** Fixed design for static previews; null = follow settings. */
    var fixedDesign: String? = null
        set(v) {
            field = v
            syncDesign()
            invalidate()
        }

    var showFps = false
    private var frames = 0
    private var fpsWindowStart = 0L
    private var fps = 0
    private val fpsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        setShadowLayer(4f, 0f, 1f, 0xFF000000.toInt())
    }

    private val onInput = Runnable { postInvalidateOnAnimation() }
    private val onSettings: () -> Unit = {
        applySettings()
        invalidate()
    }
    private val onPhotos: () -> Unit = {
        loadPhoto()
        invalidate()
    }
    private val onLeds: () -> Unit = { invalidate() }
    private val ledBuf = IntArray(10)
    private var ledFollowing = false

    init {
        applySettings()
    }

    fun applySettings() {
        style.pressed = Settings.pressedColor
        style.analog = Settings.effectiveAnalogColor
        style.triggerValues = Settings.triggerValues
        style.plate = Settings.plate
        style.deadzone = Settings.deadzone
        style.photoMode = Settings.photoMode
        showFps = live && Settings.showFps
        syncDesign()
        loadPhoto()
        updateLedFollowing()
    }

    /** Follow Flydroid PAD's lighting only while the Vader design is on screen. */
    private fun updateLedFollowing() {
        val want = isAttachedToWindow && skinId == "vader" && Settings.vaderLedSync
        if (want == ledFollowing) return
        ledFollowing = want
        if (want) LedSync.acquire(context) else LedSync.release()
    }

    private fun loadPhoto() {
        style.photo = if (style.photoMode) PhotoStore.get(context, skinId) else null
    }

    private fun syncDesign() {
        val want = fixedDesign ?: Settings.design.let {
            if (it == "auto") InputEngine.activeDesign ?: Settings.lastAutoDesign else it
        }
        if (want != skinId) {
            skinId = want
            skin = Skins.create(want)
            loadPhoto()
            updateLedFollowing()
        }
    }

    /** Ask the display for this refresh rate while the view is visible (Android 15+). */
    fun requestRate(hz: Float) {
        if (Build.VERSION.SDK_INT >= 35) {
            requestedFrameRate = if (hz > 0f) hz else View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (live) InputEngine.addListener(onInput)
        Settings.addListener(onSettings)
        PhotoStore.addListener(onPhotos)
        LedSync.addListener(onLeds)
        updateLedFollowing()
    }

    override fun onDetachedFromWindow() {
        InputEngine.removeListener(onInput)
        Settings.removeListener(onSettings)
        PhotoStore.removeListener(onPhotos)
        LedSync.removeListener(onLeds)
        if (ledFollowing) {
            ledFollowing = false
            LedSync.release()
        }
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val ratio = skin.height() / skin.width()
        val hMode = MeasureSpec.getMode(heightMeasureSpec)
        val h = if (hMode == MeasureSpec.EXACTLY) MeasureSpec.getSize(heightMeasureSpec) else (w * ratio).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        if (live) {
            InputEngine.snapshot(snap)
            if (fixedDesign == null && Settings.design == "auto") syncDesign()
        }
        style.led = null
        if (ledFollowing) {
            val next = LedSync.colorsNow(ledBuf)
            if (next != null) {
                style.led = ledBuf
                if (next >= 0) postInvalidateDelayed(maxOf(8L, next))
            }
        }
        val s = minOf(width / skin.width(), height / skin.height())
        val dx = (width - skin.width() * s) / 2f
        val dy = (height - skin.height() * s) / 2f
        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(s, s)
        gfx.canvas = canvas
        skin.draw(gfx, snap, style)
        canvas.restore()

        if (showFps) {
            val now = SystemClock.uptimeMillis()
            frames++
            if (now - fpsWindowStart >= 1000) {
                fps = frames
                frames = 0
                fpsWindowStart = now
            }
            val hz = display?.refreshRate?.toInt() ?: 0
            fpsPaint.textSize = maxOf(18f, width * 0.035f)
            canvas.drawText("$fps fps / ${hz}Hz", width * 0.5f - fpsPaint.measureText("$fps fps / ${hz}Hz") / 2f,
                height - fpsPaint.textSize * 0.4f, fpsPaint)
            // Keep counting while the panel is on screen so the number stays honest.
            postInvalidateOnAnimation()
        }
    }
}
