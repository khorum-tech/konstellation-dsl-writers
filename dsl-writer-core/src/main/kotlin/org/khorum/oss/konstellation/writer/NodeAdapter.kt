package org.khorum.oss.konstellation.writer

/**
 * Decides how a value is written, ahead of the built-in rules. Return `null` to leave the value
 * to the next adapter, and in the end to the built-in rules.
 *
 * ```kotlin
 * val durations = NodeAdapter { value, _ ->
 *     (value as? java.time.Duration)?.let { NumberNode(it.toMinutes()) }
 * }
 * ```
 */
public fun interface NodeAdapter {
    /**
     * Returns the node for [value], or `null` to pass. [mapper] maps nested values with the same
     * settings, for an adapter that writes an object of its own.
     */
    public fun toNode(value: Any, mapper: DslNodeMapper): DslNode?

    public companion object {
        /** Handles values of type [T] only. */
        public inline fun <reified T : Any> forType(
            crossinline toNode: (value: T, mapper: DslNodeMapper) -> DslNode,
        ): NodeAdapter = NodeAdapter { value, mapper -> if (value is T) toNode(value, mapper) else null }
    }
}
