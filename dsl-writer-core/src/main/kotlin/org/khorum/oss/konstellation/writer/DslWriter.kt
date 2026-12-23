package org.khorum.oss.konstellation.writer

/**
 * Writes a value in one text format. Every writer in konstellation-dsl-writers implements it,
 * so code that writes configuration can take any format.
 */
public interface DslWriter {
    /** Writes [value] and returns the text. */
    public fun write(value: Any?): String = buildString { write(value, this) }

    /** Writes [value] to [out]. */
    public fun write(value: Any?, out: Appendable)
}
