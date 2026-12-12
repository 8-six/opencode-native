package dev.eightsix.opencode.core.common

import android.util.Log
import java.util.concurrent.ConcurrentLinkedDeque

/**
 * Logging facade (02 §8). Logcat plus an in-memory ring buffer exportable from About.
 * Never pass message text, file contents, tokens, passwords, server URLs or pairing codes.
 */
object OcLog {
    private const val CAPACITY = 2_000
    private val buffer = ConcurrentLinkedDeque<String>()

    fun d(
        tag: String,
        message: String,
    ) = record('D', tag, message, null)

    fun i(
        tag: String,
        message: String,
    ) = record('I', tag, message, null)

    fun w(
        tag: String,
        message: String,
        cause: Throwable? = null,
    ) = record('W', tag, message, cause)

    fun e(
        tag: String,
        message: String,
        cause: Throwable? = null,
    ) = record('E', tag, message, cause)

    fun snapshot(): List<String> = buffer.toList()

    private fun record(
        level: Char,
        tag: String,
        message: String,
        cause: Throwable?,
    ) {
        val line = "${System.currentTimeMillis()} $level/$tag: $message${cause?.let { " (${it.javaClass.simpleName})" } ?: ""}"
        buffer.addLast(line)
        while (buffer.size > CAPACITY) buffer.pollFirst()
        runCatching {
            when (level) {
                'D' -> Log.d(tag, message)
                'I' -> Log.i(tag, message)
                'W' -> Log.w(tag, message, cause)
                else -> Log.e(tag, message, cause)
            }
        }
    }
}
