package io.openinterval

import org.junit.Assert.assertEquals
import org.junit.Test

class CameraFocusTest {
    private val gate = CameraFocus("camera", "lite")

    @Test
    fun splashThenPreview() {
        gate.observe("camera", 1)
        assertEquals(-1, gate.stable(1, 0))
        gate.observe("camera", 2)
        assertEquals(-1, gate.stable(2, 200))
        assertEquals(2, gate.stable(2, 650))
    }

    @Test
    fun transientEventsDoNotDismissCamera() {
        gate.observe("camera", 5)
        gate.stable(5, 0)
        gate.observe("lite", 9)
        gate.observe("system", 12)
        gate.observe(null, -1)
        assertEquals(5, gate.stable(5, 500))
    }

    @Test
    fun lossIsImmediateAndReturnMustSettle() {
        gate.observe("camera", 5)
        gate.stable(5, 0)
        assertEquals(5, gate.stable(5, 500))
        assertEquals(-1, gate.stable(9, 501))
        assertEquals(-1, gate.stable(5, 520))
        assertEquals(5, gate.stable(5, 1000))
        gate.observe("other", 5)
        assertEquals(-1, gate.stable(5, 1001))
    }

    @Test
    fun unknownFocusCannotArm() {
        assertEquals(-1, gate.stable(8, 0))
        assertEquals(-1, gate.stable(8, 1000))
        gate.observe("camera", 8)
        assertEquals(-1, gate.stable(8, 1010))
        assertEquals(8, gate.stable(8, 1510))
    }
}
