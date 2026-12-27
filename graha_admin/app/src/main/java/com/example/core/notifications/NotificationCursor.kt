package com.example.core.notifications

/** Per authenticated app session. The first snapshot is a baseline; later snapshots identify new IDs.
 * Deleted IDs remain seen so transient reloads cannot replay a notification. */
internal class NotificationCursor {
    private var initialized = false
    private val seen = mutableSetOf<String>()
    fun reset() { initialized = false; seen.clear() }
    fun newIds(ids: Collection<String>): Set<String> {
        val fresh = if (initialized) ids.filterNot { it in seen }.toSet() else emptySet()
        seen.addAll(ids)
        initialized = true
        return fresh
    }
}
