package io.openinterval

import android.accessibilityservice.*
import android.app.KeyguardManager
import android.content.*
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.view.accessibility.*
import android.widget.*
import kotlin.coroutines.resume
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class ShutterService : AccessibilityService() {
    companion object {
        val live = MutableStateFlow<ShutterService?>(null)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val prefs by lazy { getSharedPreferences("positions", 0) }

    private fun now() = SystemClock.elapsedRealtime()

    private val engine = CaptureEngine(scope, ::now, ::tap)
    private val state
        get() = engine.state.value

    private var camera = ""
    private var plan = Plan()
    private var panel: LinearLayout? = null
    private var mark: View? = null
    private var ticker: Job? = null
    private var id = -1
    private lateinit var gate: CameraFocus
    private var deadline = 0L
    private var x = 0
    private var y = 0
    private var key = ""

    private var busyUntil = 0L
    private var editing = false
    private lateinit var info: TextView
    private lateinit var content: LinearLayout
    private lateinit var amount: TextView
    private lateinit var interval: TextView
    private lateinit var timer: TextView
    private val screen =
        object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                close("Screen off")
            }
        }

    override fun onServiceConnected() {
        if (live.value === this) return
        live.value = this
        registerReceiver(screen, IntentFilter(Intent.ACTION_SCREEN_OFF))
        scope.launch { engine.state.collect { render() } }
    }

    override fun onInterrupt() = close("Interrupted")

    override fun onUnbind(intent: Intent): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        scope.cancel()
        super.onDestroy()
    }

    private fun disconnect() {
        if (live.value === this) {
            live.value = null
            unregisterReceiver(screen)
        }
        close("Disconnected")
    }

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        if (ticker != null && geometry() != key) reconcile()
    }

    private fun geometry(): String {
        val d = wm.defaultDisplay
        val size = Point().also { d.getRealSize(it) }
        return "${camera}/${d.rotation}/${size.x}/${size.y}/${resources.displayMetrics.densityDpi}"
    }

    fun arm(pkg: String) {
        close("New setup")
        camera = pkg
        key = geometry()
        plan =
            Plan(
                delayMs = prefs.getLong("delay", 3000),
                a = prefs.getLong("interval", 21000),
                count = prefs.getInt("count", 300),
            )
        engine.configure()
        gate = CameraFocus(camera, packageName)
        deadline = now() + 20000
        ticker =
            scope.launch {
                while (isActive) {
                    reconcile()
                    if (state.active) render()
                    delay(
                        if (panel == null) 150
                        else if (state.active && state.due - now() in 1..1500) 200 else 750
                    )
                }
            }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (ticker == null) return
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
            gate.observe(e.packageName?.toString(), e.windowId)
        reconcile()
    }

    private fun focusedId(): Int {
        if (!power.isInteractive || getSystemService(KeyguardManager::class.java).isKeyguardLocked)
            return -1
        return windows
            .singleOrNull { it.isFocused && it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            ?.id ?: -1
    }

    private fun focused() = id >= 0 && focusedId() == id

    private fun reconcile() {
        val stamp = now()
        val current = geometry()
        val stable = gate.stable(focusedId(), stamp)
        if (panel != null && (stable != id || key != current)) {
            // No gesture survives a focus loss. Only the idle controls can return.
            engine.stop("Camera changed")
            detachPanel()
            deadline = stamp + 8000
        }
        key = current
        if (panel == null) {
            if (stamp >= deadline) {
                close("Camera unavailable")
                return
            }
            if (stable >= 0) {
                id = stable
                engine.configure()
                show()
            }
        } else if (state.active && !safe()) {
            engine.stop("Target obstructed", true)
        }
    }

    private fun bounds(w: AccessibilityWindowInfo) = Rect().also { w.getBoundsInScreen(it) }

    private fun rect(v: View): Rect {
        val pos = IntArray(2)
        v.getLocationOnScreen(pos)
        return Rect(pos[0], pos[1], pos[0] + v.width, pos[1] + v.height)
    }

    private fun safe(): Boolean {
        val v = panel ?: return false
        if (mark != null || !focused() || geometry() != key || rect(v).contains(x, y)) return false
        val list = windows
        val camera = list.firstOrNull { it.id == id } ?: return false
        return bounds(camera).contains(x, y) &&
            list.none { it.layer > camera.layer && bounds(it).contains(x, y) }
    }

    private suspend fun tap(ms: Long): Boolean {
        if (now() < busyUntil || !safe()) {
            engine.stop("Unsafe target", true)
            return false
        }
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val gesture =
            GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, ms))
                .build()
        busyUntil = now() + ms
        return suspendCancellableCoroutine { c ->
            val cb =
                object : GestureResultCallback() {
                    override fun onCompleted(g: GestureDescription) {
                        if (c.isActive) c.resume(true)
                    }

                    override fun onCancelled(g: GestureDescription) {
                        if (c.isActive) c.resume(false)
                    }
                }
            if (!dispatchGesture(gesture, cb, null)) c.resume(false)
        }
    }

    private fun dp(n: Int) = (resources.displayMetrics.density * n).toInt()

    private fun attach(v: View, left: Int, top: Int, width: Int) {
        val lp =
            WindowManager.LayoutParams(
                width,
                -2,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT,
            )
        lp.gravity = Gravity.TOP or Gravity.LEFT
        lp.x = left
        lp.y = top
        wm.addView(v, lp)
    }

    private fun drag(handle: View, v: View) {
        var dx = 0f
        var dy = 0f
        handle.setOnTouchListener { _, e ->
            val lp = v.layoutParams as WindowManager.LayoutParams
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    dx = e.rawX - lp.x
                    dy = e.rawY - lp.y
                }
                MotionEvent.ACTION_MOVE -> {
                    val frame = Rect()
                    v.getWindowVisibleDisplayFrame(frame)
                    lp.x = (e.rawX - dx).toInt().coerceIn(0, maxOf(0, frame.width() - v.width))
                    lp.y = (e.rawY - dy).toInt().coerceIn(0, maxOf(0, frame.height() - v.height))
                    wm.updateViewLayout(v, lp)
                }
                MotionEvent.ACTION_UP ->
                    if (v === panel)
                        prefs.edit().putInt(key + "l", lp.x).putInt(key + "t", lp.y).apply()
            }
            true
        }
    }

    private fun aim() {
        if (state.active || mark != null) return
        val m =
            object : View(this) {
                    private val paint =
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = dp(2).toFloat()
                            color = Color.RED
                        }

                    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(dp(64), dp(64))

                    override fun onDraw(canvas: Canvas) {
                        val r = width / 2f
                        canvas.drawCircle(r, r, r * 0.75f, paint)
                        canvas.drawLine(0f, r, width.toFloat(), r, paint)
                        canvas.drawLine(r, 0f, r, height.toFloat(), paint)
                    }
                }
                .apply {
                    contentDescription = "Drag shutter target"
                    setBackgroundColor(0x33000000)
                }
        mark = m
        attach(m, prefs.getInt(key + "x", dp(100)), prefs.getInt(key + "y", dp(220)), dp(64))
        drag(m, m)
    }

    private val blue = 0xff6edfff.toInt()
    private val red = 0xffff666e.toInt()

    private fun rounded(color: Int, r: Int = 11) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(r).toFloat()
        }

    private fun row(parent: LinearLayout) = LinearLayout(this).also { parent.addView(it, -1, -2) }

    private fun cell(
        parent: LinearLayout,
        label: String,
        weight: Float = 1f,
        h: Int = 48,
        size: Float = 15f,
        color: Int = Color.WHITE,
        bg: Int = 0xff383b41.toInt(),
        action: () -> Unit = {},
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = size
            gravity = Gravity.CENTER
            setTextColor(color)
            background = rounded(bg)
            setOnClickListener { action() }
            parent.addView(
                this,
                LinearLayout.LayoutParams(0, dp(h), weight).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                },
            )
        }
    }

    private fun show() {
        val v = LinearLayout(this)
        panel = v
        v.orientation = LinearLayout.VERTICAL
        v.background = rounded(0xf5202226.toInt(), 18)
        v.setPadding(dp(6), dp(3), dp(6), dp(3))
        val header = row(v)
        val grip =
            cell(header, "", 4f, 42, bg = 0).apply {
                val icon = getDrawable(R.drawable.orbit)!!
                icon.setBounds(0, 0, dp(39), dp(39))
                setCompoundDrawables(icon, null, null, null)
                contentDescription = "Drag intervalometer"
            }
        drag(grip, v)
        cell(header, "×", 1f, 42, 34f, bg = 0) { close("Closed") }.contentDescription = "Close"
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        v.addView(content, -1, -2)
        drawControls()
        attach(
            v,
            prefs.getInt(key + "l", dp(8)),
            prefs.getInt(key + "t", dp(12)),
            minOf(dp(284), resources.displayMetrics.widthPixels),
        )
        aim()
    }

    private fun sec(ms: Long) = if (ms % 1000 == 0L) "${ms/1000}" else "${ms/1000.0}"

    private fun drawControls() {
        editing = false
        content.removeAllViews()
        val inputs = row(content)
        timer = cell(inputs, "", 1f, 100, 14f, blue, 0xff303239.toInt()) { edit(0) }
        val fields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        inputs.addView(fields, LinearLayout.LayoutParams(0, -2, 3.3f))
        amount = cell(row(fields), "") { edit(1) }
        val second = row(fields)
        interval = cell(second, "", 3f) { edit(2) }
        cell(second, "+", 1f, 48, 26f, blue) {
                if (!state.active) {
                    plan = plan.copy(a = minOf(86400000L, plan.a + 1000))
                    save()
                }
            }
            .contentDescription = "Add one second"
        val start = row(content)
        cell(start, "Start") { begin(false) }
        cell(start, "Start (∞)") { begin(true) }
        cell(start, "STOP", color = red) {
            engine.stop()
            render()
        }
        val foot = row(content)
        cell(foot, "⊕", size = 31f, color = red, bg = 0) {
                if (!state.active) {
                    mark?.let { wm.removeViewImmediate(it) }
                    mark = null
                    prefs.edit().remove(key + "x").remove(key + "y").apply()
                    aim()
                }
            }
            .contentDescription = "Reposition shutter target"
        info = cell(foot, "--:--", 2.4f, 48, 16f, blue, 0)
        drag(info, panel!!)
        cell(foot, "↺", size = 29f, bg = 0) {
                engine.stop()
                engine.configure()
                plan = Plan(delayMs = 3000)
                save()
            }
            .contentDescription = "Reset"
        render()
    }

    private fun save() {
        prefs
            .edit()
            .putLong("delay", plan.delayMs)
            .putLong("interval", plan.a)
            .putInt("count", plan.count)
            .apply()
        render()
    }

    private fun edit(which: Int) {
        if (state.active) return
        editing = true
        content.removeAllViews()
        val label = listOf("Timer (s)", "Images", "Interval (s)")[which]
        var digits = ""
        val display = cell(row(content), label, size = 17f, color = blue, bg = 0)
        for (keys in
            listOf(
                listOf("1", "2", "3", "⌫"),
                listOf("4", "5", "6", "Cancel"),
                listOf("7", "8", "9", "OK"),
                listOf("0", "."),
            )) {
            val line = row(content)
            for (k in keys) {
                if (k == "." && which == 1) continue
                cell(line, k, h = 42, color = if (k == "OK") blue else Color.WHITE) {
                    when (k) {
                        "Cancel" -> drawControls()
                        "⌫" -> digits = digits.dropLast(1)
                        "OK" -> {
                            val n = digits.toBigDecimalOrNull()
                            val ms = n?.movePointRight(3)?.toLong() ?: -1L
                            val next =
                                when (which) {
                                    0 -> plan.copy(delayMs = ms)
                                    1 -> plan.copy(count = digits.toIntOrNull() ?: 0)
                                    else -> plan.copy(a = ms)
                                }
                            if (n != null && next.valid()) {
                                plan = next
                                drawControls()
                                save()
                            } else {
                                display.text =
                                    listOf("0 – 86400 s", "1 – 10000", "0.1 – 86400 s")[which]
                                digits = ""
                                return@cell
                            }
                        }
                        "." -> if ('.' !in digits) digits = digits.ifEmpty { "0" } + "."
                        else ->
                            if (digits.length < 7 && ('.' !in digits || digits.endsWith(".")))
                                digits += k
                    }
                    display.text = "$label   $digits"
                }
            }
        }
    }

    private fun begin(unlimited: Boolean) {
        if (state.active || now() < busyUntil) return
        mark?.let { m ->
            val r = rect(m)
            if (r.isEmpty || rect(panel!!).contains(r.centerX(), r.centerY())) {
                info.text = "Move target"
                return
            }
            x = r.centerX()
            y = r.centerY()
            val lp = m.layoutParams as WindowManager.LayoutParams
            prefs.edit().putInt(key + "x", lp.x).putInt(key + "y", lp.y).apply()
            wm.removeViewImmediate(m)
            mark = null
        }
        if (!focused() || rect(panel!!).contains(x, y) || geometry() != key) {
            info.text = "Check target"
            aim()
            return
        }
        plan = plan.copy(unlimited = unlimited)
        engine.start(plan)
        render()
    }

    private fun render() {
        val v = panel ?: return
        if (editing) return
        val p = state
        timer.text = "Timer\n\n${sec(plan.delayMs)}s"
        amount.text =
            if (p.active) "#Images    ${p.ok} / ${if(plan.unlimited)"∞" else plan.count}"
            else "#Images      ${plan.count}"
        interval.text = "Interval   ${sec(plan.a)}s"
        val s = (p.due - now()).coerceAtLeast(0)
        info.text =
            when {
                p.active ->
                    if (s < 10000) "%.1f s".format(s / 1000.0)
                    else "%02d:%02d".format(s / 60000, s / 1000 % 60)
                p.phase == Phase.ERROR -> "Failed"
                p.phase == Phase.COMPLETED -> "${p.ok} taps"
                else -> "--:--"
            }
        if (!v.isAttachedToWindow) return
        val lp = v.layoutParams as WindowManager.LayoutParams
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if ((lp.flags and flag != 0) != p.active) {
            lp.flags = if (p.active) lp.flags or flag else lp.flags and flag.inv()
            wm.updateViewLayout(v, lp)
        }
    }

    private fun close(reason: String) {
        ticker?.cancel()
        ticker = null
        engine.stop(reason)
        detachPanel()
    }

    private fun detachPanel() {
        listOfNotNull(mark, panel).forEach { wm.removeViewImmediate(it) }
        mark = null
        panel = null
        id = -1
    }
}
