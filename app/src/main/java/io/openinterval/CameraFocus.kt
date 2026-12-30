package io.openinterval

/** Window events and Android's focused-window list can arrive in either order. */
internal class CameraFocus(private val camera: String, private val own: String) {
    private val known = linkedSetOf<Int>()
    private var candidate = -1
    private var since = 0L

    fun observe(pkg: String?, window: Int) {
        if (window < 0 || pkg == own) return
        if (pkg == camera) {
            known.add(window)
            if (known.size > 4) known.remove(known.first())
        } else if (!pkg.isNullOrEmpty()) {
            known.remove(window)
        }
    }

    fun stable(focus: Int, now: Long): Int {
        val next = if (focus in known) focus else -1
        if (candidate != next) {
            candidate = next
            since = now
        }
        return if (now - since >= 450) candidate else -1
    }
}
