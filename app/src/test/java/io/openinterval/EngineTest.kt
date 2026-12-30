package io.openinterval

import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EngineTest {
    private val fast = Plan(0, 100, 200, press = 30)

    @Test
    fun fixed300() = runTest {
        val times = mutableListOf<Long>()
        val e =
            CaptureEngine(this, { currentTime }) {
                times.add(currentTime)
                delay(37)
                true
            }
        assertTrue(e.start(Plan()))
        assertFalse(e.start(Plan()))
        advanceUntilIdle()
        assertEquals((0L..299).map { 5000 + 21000 * it }, times)
        assertEquals(Phase.COMPLETED, e.state.value.phase)
    }

    @Test
    fun tenThousand() = runTest {
        val e =
            CaptureEngine(this, { currentTime }) {
                delay(it)
                true
            }
        e.start(fast.copy(count = 10000, alternate = true))
        advanceUntilIdle()
        assertEquals(10000L, e.state.value.ok)
        assertEquals(1499830L, currentTime)
    }

    @Test
    fun pauseUnlimited() = runTest {
        val e = CaptureEngine(this, { currentTime }) { true }
        e.start(fast.copy(unlimited = true))
        advanceTimeBy(301)
        e.pause()
        advanceTimeBy(9999)
        assertEquals(4L, e.state.value.n)
        e.resume()
        advanceTimeBy(101)
        e.stop()
        advanceUntilIdle()
        assertEquals(5L, e.state.value.n)
    }

    @Test
    fun stopCountdown() = runTest {
        val e = CaptureEngine(this, { currentTime }) { error("unexpected") }
        e.configure()
        assertEquals(Phase.CONFIGURING, e.state.value.phase)
        e.start(Plan())
        advanceTimeBy(4999)
        e.stop()
        advanceUntilIdle()
        assertEquals(0L, e.state.value.n)
    }

    @Test
    fun inFlightStop() = runTest {
        var released = false
        val e =
            CaptureEngine(this, { currentTime }) {
                try {
                    delay(500)
                    true
                } finally {
                    released = true
                }
            }
        e.start(fast)
        runCurrent()
        e.stop()
        advanceUntilIdle()
        assertTrue(released)
        assertEquals(0L, e.state.value.n)
    }

    @Test
    fun rejectionAndCancelledCallbacks() = runTest {
        val e =
            CaptureEngine(this, { currentTime }) {
                delay(1)
                false
            }
        e.start(fast)
        advanceUntilIdle()
        assertEquals(3L, e.state.value.failed)
        assertEquals(Phase.ERROR, e.state.value.phase)
    }

    @Test
    fun lateCompletion() = runTest {
        val times = mutableListOf<Long>()
        val e =
            CaptureEngine(this, { currentTime }) {
                times.add(currentTime)
                delay(301)
                true
            }
        e.start(fast.copy(count = 3))
        advanceUntilIdle()
        assertEquals(listOf(0L, 401L, 802L), times)
    }

    @Test
    fun validation() {
        listOf(
                fast.copy(press = 100),
                fast.copy(count = 0),
                fast.copy(count = 10001),
                fast.copy(delayMs = -1),
                fast.copy(bulb = true, press = 60001, a = 70000),
                fast.copy(alternate = true, b = 50),
            )
            .forEach { assertFalse(it.valid()) }
        assertTrue(fast.copy(bulb = true, press = 60000, a = 61000).valid())
    }

    @Test
    fun duration() {
        assertEquals(6304000L, Plan().total())
        val c = fast.copy(alternate = true, count = 4)
        assertEquals(20400L, c.total())
    }

    @Test
    fun rejectSwitch() {
        assertTrue(matchesCamera("camera", "camera", "app", null))
        assertFalse(matchesCamera("camera", "settings", "app", null))
        assertFalse(matchesCamera("camera", null, "app", null))
        assertFalse(matchesCamera("app", "app", "app", "MainActivity"))
    }

    @Test
    fun timeoutFailsClosed() = runTest {
        val e =
            CaptureEngine(this, { currentTime }) {
                delay(9999)
                true
            }
        e.start(fast)
        advanceUntilIdle()
        assertEquals(Phase.ERROR, e.state.value.phase)
        assertEquals(1L, e.state.value.failed)
    }
}
