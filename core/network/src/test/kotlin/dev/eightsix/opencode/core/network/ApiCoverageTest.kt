package dev.eightsix.opencode.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Contract test (11 §2.5): every openapi operationId is implemented (`@Operation`), excluded
 * (docs/spec/api/excluded-operations.txt) or still pending (src/test/resources/pending-operations.txt).
 * The pending list may only shrink: implementing an operation requires removing it from the list.
 */
class ApiCoverageTest {
    private val specDir =
        generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "docs/spec/api") }.first { it.isDirectory }

    private fun lines(file: File) =
        file
            .readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toSet()

    private val implemented: Set<String> =
        (OpenCodeApi::class.java.declaredMethods.toList() + EventStream::class.java.declaredMethods.toList())
            .mapNotNull { it.getAnnotation(Operation::class.java)?.id }
            .toSet()

    private val all: Set<String> =
        Json
            .parseToJsonElement(File(specDir, "openapi.json").readText())
            .jsonObject["paths"]!!
            .jsonObject
            .values
            .flatMap { path -> path.jsonObject.values.mapNotNull { (it as? JsonObject)?.get("operationId")?.jsonPrimitive?.content } }
            .toSet()

    private val excluded = lines(File(specDir, "excluded-operations.txt"))
    private val pending = lines(File(javaClass.getResource("/pending-operations.txt")!!.toURI()))

    @Test
    fun everyOperationIsAccountedFor() {
        val unaccounted = all - implemented - excluded - pending
        assertEquals("Operations missing from code, excluded and pending lists", emptySet<String>(), unaccounted)
    }

    @Test
    fun pendingListOnlyHoldsUnimplementedOperations() {
        assertEquals("Remove implemented operations from pending-operations.txt", emptySet<String>(), pending.intersect(implemented))
    }

    @Test
    fun implementedOperationsExistInTheSpec() {
        assertEquals("@Operation ids not in openapi.json", emptySet<String>(), implemented - all)
    }

    @Test
    fun excludedOperationsExistInTheSpec() {
        assertEquals(emptySet<String>(), excluded - all)
    }
}
