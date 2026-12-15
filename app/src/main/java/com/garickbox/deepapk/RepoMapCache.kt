package com.garickbox.deepapk

/**
 * Кэш карт символов для fs_map: TTL 5 минут, сброс при любой записи в SAF.
 * Чистый Kotlin — часы инжектятся для JVM-тестов.
 */
internal object RepoMapCache {
    private const val TTL_MS = 5 * 60_000L
    private const val MAX_ENTRIES = 8

    private val lock = Any()
    private var store: LinkedHashMap<String, Pair<String, Long>> = LinkedHashMap()

    /** Инжект часов: только для unit-тестов. */
    internal var clock: () -> Long = { System.currentTimeMillis() }

    internal fun resetForTests() {
        synchronized(lock) { store = LinkedHashMap() }
    }

    fun get(relPath: String): String? = synchronized(lock) {
        val key = key(relPath)
        val e = store[key] ?: return null
        if (clock() - e.second > TTL_MS) {
            store.remove(key)
            return null
        }
        e.first
    }

    fun put(relPath: String, map: String) = synchronized(lock) {
        store[key(relPath)] = map to clock()
        while (store.size > MAX_ENTRIES) {
            store.remove(store.keys.first())
        }
    }

    fun invalidate() = synchronized(lock) { store.clear() }

    private fun key(relPath: String): String = relPath.trim().ifBlank { "/" }
}