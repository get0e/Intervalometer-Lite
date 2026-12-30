package io.openinterval

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class Plan(
    val delayMs: Long = 5000,
    val a: Long = 21000,
    val b: Long = 2000,
    val exposure: Long = 20000,
    val buffer: Long = 1000,
    val count: Int = 300,
    val unlimited: Boolean = false,
    val alternate: Boolean = false,
    val press: Long = 60,
    val bulb: Boolean = false,
) {
    fun interval(n: Long) = if (alternate && n % 2 == 0L) b else a

    fun span(n: Long) = a * ((n + 1) / 2) + interval(2) * (n / 2)

    fun total() = delayMs + span(count - 1L) + exposure

    fun valid() =
        delayMs in 0..86400000L &&
            count in 1..10000 &&
            exposure in 0..86400000L &&
            buffer in 0..86400000L &&
            press in 1..(if (bulb) 60000L else 499L) &&
            listOf(a, interval(2)).all { it in 100..86400000L && it > press }
}

enum class Phase {
    IDLE,
    CONFIGURING,
    COUNTDOWN,
    RUNNING,
    PAUSED,
    STOPPING,
    COMPLETED,
    ERROR,
}

data class Progress(
    val phase: Phase = Phase.IDLE,
    val ok: Long = 0,
    val failed: Long = 0,
    val due: Long = 0,
    val reason: String = "",
) {
    val n
        get() = ok + failed

    val active
        get() = phase in listOf(Phase.COUNTDOWN, Phase.RUNNING, Phase.PAUSED)
}

// Confined to a single dispatcher. A pause lets an outstanding callback settle.
class CaptureEngine(
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val send: suspend (Long) -> Boolean,
) {
    private val mutable = MutableStateFlow(Progress())
    val state = mutable.asStateFlow()
    private var p: Progress
        get() = mutable.value
        set(value) {
            mutable.value = value
        }

    private var job: Job? = null
    private var plan = Plan()
    private var pending = false
    private var frozen = 0L

    fun configure() {
        if (!p.active) p = Progress(Phase.CONFIGURING)
    }

    fun start(c: Plan): Boolean {
        if (p.active || job?.isActive == true || !c.valid()) return false
        plan = c
        p = Progress(Phase.COUNTDOWN, due = now() + c.delayMs)
        job = scope.launch { runPlan(c) }
        return true
    }

    fun stop(reason: String = "Stopped", error: Boolean = false) {
        if (!p.active) return
        p = p.copy(phase = Phase.STOPPING)
        job?.cancel()
        p = p.copy(phase = if (error) Phase.ERROR else Phase.COMPLETED, reason = reason)
    }

    fun pause() {
        if (p.active && p.phase != Phase.PAUSED) {
            frozen = (p.due - now()).coerceAtLeast(0)
            p = p.copy(phase = Phase.PAUSED)
        }
    }

    fun resume() {
        if (p.phase == Phase.PAUSED && !pending)
            p =
                p.copy(
                    phase = if (p.n == 0L) Phase.COUNTDOWN else Phase.RUNNING,
                    due = now() + maxOf(frozen, if (p.n == 0L) 250L else plan.interval(p.n)),
                )
    }

    private suspend fun runPlan(c: Plan) {
        var errors = 0
        while (currentCoroutineContext().isActive) {
            if (p.phase == Phase.PAUSED) {
                state.first { it.phase != Phase.PAUSED }
                continue
            }
            val start = now()
            if (start < p.due) {
                delay(p.due - start)
                continue
            }
            val gap = c.interval(p.n + 1)
            val deadline = maxOf(p.due + gap, start + gap - minOf(10L, (gap - c.press) / 4))
            p = p.copy(phase = Phase.RUNNING, due = deadline)
            pending = true
            val result =
                try {
                    withTimeoutOrNull(c.press + 3000) { send(c.press) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                } finally {
                    pending = false
                }
            currentCoroutineContext().ensureActive()
            errors = if (result == true) 0 else errors + 1
            p = if (result == true) p.copy(ok = p.ok + 1) else p.copy(failed = p.failed + 1)
            if (result == null || errors >= 3) {
                stop("Gesture timeout or repeated failure", true)
                return
            }
            if (!c.unlimited && p.n >= c.count) {
                p = p.copy(phase = Phase.COMPLETED, reason = "Finished")
                return
            }
            if (now() >= deadline) p = p.copy(due = now() + gap)
        }
    }
}

internal fun matchesCamera(selected: String, event: String?, own: String, activity: String?) =
    selected.isNotBlank() &&
        selected == event &&
        (event != own || activity == "io.openinterval.MockCamera")
