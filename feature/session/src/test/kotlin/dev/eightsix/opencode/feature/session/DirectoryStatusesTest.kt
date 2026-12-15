package dev.eightsix.opencode.feature.session

import org.junit.Assert.assertEquals
import org.junit.Test

class DirectoryStatusesTest {
    @Test
    fun `resolves picked folder relative to the base directory`() {
        assertEquals("/home/mauriciobraz/project", resolveProjectDirectory("/", "home/mauriciobraz/project/"))
        assertEquals("/tmp/proj/sub", resolveProjectDirectory("/tmp/proj", "sub/"))
        assertEquals("/tmp/other", resolveProjectDirectory("/tmp/proj", "../other/"))
        assertEquals("/", resolveProjectDirectory("/", ""))
    }

    @Test
    fun `propagates status and marks mixed directories modified`() {
        assertEquals(
            mapOf("src" to "modified", "src/new" to "added", "src/gone" to "deleted"),
            directoryStatuses(mapOf("src/new/file.kt" to "added", "src/gone/file.kt" to "deleted", "root.txt" to "added")),
        )
    }

    @Test
    fun `ignores a leading dot-slash and empty segments`() {
        assertEquals(mapOf("src" to "added"), directoryStatuses(mapOf("./src//file.kt" to "added")))
    }
}
