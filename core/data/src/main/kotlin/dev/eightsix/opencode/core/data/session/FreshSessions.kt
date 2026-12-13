package dev.eightsix.opencode.core.data.session

import java.util.concurrent.ConcurrentHashMap

/** Ids of sessions this process just created and that have no message yet; an empty one is deleted when its screen closes. */
object FreshSessions {
    private val ids: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun add(id: String) {
        ids += id
    }

    /** Removes [id] and returns true if it was still fresh. */
    fun take(id: String): Boolean = ids.remove(id)
}
