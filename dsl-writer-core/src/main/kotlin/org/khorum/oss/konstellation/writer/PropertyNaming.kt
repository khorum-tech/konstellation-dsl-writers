package org.khorum.oss.konstellation.writer

/**
 * How property names become keys. Only property names change: map keys are written as given,
 * and [WriterName] always wins.
 */
public fun interface PropertyNaming {
    /** Returns the key to write for the property called [propertyName]. */
    public fun keyFor(propertyName: String): String

    public companion object {
        /** Keeps the property name: `timeoutMinutes`. */
        public val AS_IS: PropertyNaming = PropertyNaming { it }

        /** `timeoutMinutes` becomes `timeout_minutes`. */
        public val SNAKE_CASE: PropertyNaming = PropertyNaming { words(it).joinToString("_") }

        /** `timeoutMinutes` becomes `timeout-minutes`. */
        public val KEBAB_CASE: PropertyNaming = PropertyNaming { words(it).joinToString("-") }

        /** `timeoutMinutes` becomes `TIMEOUT_MINUTES`. */
        public val SCREAMING_SNAKE_CASE: PropertyNaming =
            PropertyNaming { words(it).joinToString("_") { word -> word.uppercase() } }

        /**
         * Splits a camelCase name into lowercase words. An uppercase run is one word, so
         * `httpURLPath` gives `http`, `url`, `path`. Underscores and dashes also split.
         */
        internal fun words(name: String): List<String> {
            val words = mutableListOf<String>()
            val current = StringBuilder()
            fun flush() {
                if (current.isNotEmpty()) words += current.toString().lowercase()
                current.clear()
            }
            name.forEachIndexed { i, c ->
                val prev = name.getOrNull(i - 1)
                val next = name.getOrNull(i + 1)
                when {
                    c == '_' || c == '-' || c.isWhitespace() -> flush()
                    c.isUpperCase() && prev != null && (prev.isLowerCase() || prev.isDigit()) -> {
                        flush()
                        current.append(c)
                    }
                    c.isUpperCase() && prev?.isUpperCase() == true && next?.isLowerCase() == true -> {
                        flush()
                        current.append(c)
                    }
                    else -> current.append(c)
                }
            }
            flush()
            return words
        }
    }
}
