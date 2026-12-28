package neyustira.housave.core.common

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppResultTest {

    @Test
    fun runCatchingCancellable_returnsSuccessOnNormalExecution() {
        val result = runCatchingCancellable { 42 }

        assertTrue(result is AppResult.Success)
        assertEquals(42, result.getOrNull())
    }

    @Test
    fun runCatchingCancellable_wrapsNonCancellationExceptionInError() {
        val failure = IllegalStateException("disk full")
        val result = runCatchingCancellable<Int> { throw failure }

        assertTrue(result is AppResult.Error)
        val error = result as AppResult.Error
        assertEquals(failure, error.throwable)
        assertEquals("disk full", error.message)
        assertNull(result.getOrNull())
    }

    @Test(expected = CancellationException::class)
    fun runCatchingCancellable_rethrowsCancellationException() {
        runCatchingCancellable<Unit> {
            throw CancellationException("job cancelled")
        }
    }

    @Test
    fun map_transformsSuccessAndLeavesErrorUnchanged() {
        val success = AppResult.Success(10).map { it * 2 }
        assertEquals(AppResult.Success(20), success)

        val failure = IllegalArgumentException("bad input")
        val error: AppResult<Int> = AppResult.Error(failure)
        val mappedError = error.map { it * 2 }
        assertEquals(error, mappedError)
    }
}
