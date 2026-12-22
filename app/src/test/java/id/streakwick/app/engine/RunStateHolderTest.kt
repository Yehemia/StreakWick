package id.streakwick.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunStateHolderTest {

    @Test
    fun atomicMutexRejectsConcurrentTriggerUntilReleased() {
        val holder = RunStateHolder()
        assertTrue(holder.tryAcquire())
        assertFalse(holder.tryAcquire())
        assertTrue(holder.isRunning())

        holder.updateProgress(
            currentIndex = 2,
            totalTargets = 5,
            currentTargetLabel = "@budi",
            sentCount = 1,
            failedCount = 0,
        )
        val running = holder.state.value as LiveRunState.Running
        assertEquals(2, running.currentIndex)
        assertEquals("@budi", running.currentTargetLabel)
        assertFalse(running.stopping)

        holder.requestStop()
        assertTrue(holder.isStopRequested())
        assertTrue((holder.state.value as LiveRunState.Running).stopping)

        holder.release()
        assertFalse(holder.isRunning())
        assertEquals(LiveRunState.Idle, holder.state.value)
        assertTrue(holder.tryAcquire())
        holder.forceRelease()
    }
}
