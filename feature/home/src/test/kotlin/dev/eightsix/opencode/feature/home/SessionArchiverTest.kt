package dev.eightsix.opencode.feature.home

import dev.eightsix.opencode.core.common.AppError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionArchiverTest {
    @Test
    fun `failed unarchive reports an error and no success`() =
        runTest {
            val errors = mutableListOf<AppError>()
            val unarchived = mutableListOf<String>()
            val archiver =
                SessionArchiver(
                    update = { _, _ -> throw AppError.Network(java.io.IOException("offline")) },
                    afterUnarchive = {},
                    onUnarchived = { unarchived += it },
                    onError = { errors += it },
                )
            archiver.unarchive("s1")
            assertTrue(unarchived.isEmpty())
            assertEquals(1, errors.size)
            assertTrue(errors.single() is AppError.Network)
        }

    @Test
    fun `undo during delayed unarchive ends archived`() =
        runTest {
            val updates = mutableListOf<Boolean>()
            var archived = false
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val unarchived = mutableListOf<String>()
            val errors = mutableListOf<AppError>()
            val archiver =
                SessionArchiver(
                    update = { _, value ->
                        updates += value
                        if (updates.size == 1) {
                            started.complete(Unit)
                            release.await()
                        }
                        archived = value
                    },
                    afterUnarchive = {},
                    onUnarchived = { unarchived += it },
                    onError = { errors += it },
                )
            val unarchiveJob = launch { archiver.unarchive("s1") }
            val undoJob = launch { archiver.archiveAgain("s1") }
            started.await()
            runCurrent()
            assertEquals(listOf(false), updates)
            release.complete(Unit)
            joinAll(unarchiveJob, undoJob)
            assertEquals(listOf(false, true), updates)
            assertTrue(archived)
            assertEquals(listOf("s1"), unarchived)
            assertTrue(errors.isEmpty())
        }
}
