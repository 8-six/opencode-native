package dev.eightsix.opencode.core.common

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class OcResultTest {
    @Test
    fun wrapsSuccess() =
        runTest {
            assertEquals(OcResult.Success(2), ocResult { 1 + 1 })
        }

    @Test
    fun mapsIoToNetworkError() =
        runTest {
            val r = ocResult<Unit> { throw IOException("x") }
            assertTrue((r as OcResult.Failure).error is AppError.Network)
        }

    @Test
    fun keepsAppErrors() =
        runTest {
            val r = ocResult<Unit> { throw AppError.Unauthorized }
            assertEquals(AppError.Unauthorized, (r as OcResult.Failure).error)
        }

    @Test
    fun detectsSessionBusy() {
        assertTrue(AppError.Conflict("SessionBusyError").isSessionBusy)
    }
}
