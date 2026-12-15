package dev.eightsix.opencode.feature.session

import dev.eightsix.opencode.core.model.ShellOutput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Follows a running shell: reads pages from [fetch] from the current cursor without gaps, appends output and polls
 * again every [pollMs] once the server is caught up. Never returns while the shell is still running; the caller
 * cancels the coroutine when the shell finishes or leaves composition.
 */
internal suspend fun followShellOutput(
    shellId: String,
    initial: ShellOutput,
    pollMs: Long,
    fetch: suspend (String, Long) -> ShellOutput?,
    onUpdate: (ShellOutput) -> Unit,
) {
    var current = initial
    val text = StringBuilder(initial.output)
    while (true) {
        val page =
            try {
                fetch(shellId, current.cursor)
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                null
            }
        if (page != null) {
            if (page.output.isNotEmpty()) text.append(page.output)
            current =
                current.copy(
                    output = text.toString(),
                    cursor = page.cursor,
                    size = page.size,
                    truncated = current.truncated || page.truncated,
                )
            onUpdate(current)
            if (page.cursor < page.size) continue
        }
        delay(pollMs)
    }
}
