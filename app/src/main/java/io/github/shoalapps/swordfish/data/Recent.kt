package io.github.shoalapps.swordfish.data

/** Remembers the last [most] answers for [keepMs], so going back to a page doesn't load it again. */
class Recent<T>(private val most: Int, private val keepMs: Long, private val now: () -> Long = System::currentTimeMillis) {
    private val known = object : LinkedHashMap<Any, Pair<Long, T>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, Pair<Long, T>>?) = size > most
    }

    @Synchronized operator fun get(key: Any): T? = known[key]?.takeIf { now() - it.first in 0..keepMs }?.second
    @Synchronized operator fun set(key: Any, value: T) { known[key] = now() to value }

    /** What's remembered for [key], or what [find] comes up with. A failure isn't remembered. */
    suspend fun orElse(key: Any, find: suspend () -> T): T = get(key) ?: find().also { set(key, it) }
}
