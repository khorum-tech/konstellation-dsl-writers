package org.khorum.oss.konstellation.writer

/**
 * Thrown when a value can't be written, for example because it refers back to itself.
 *
 * @property path where in the value the problem is, such as `workflow.jobs.build.steps[2]`.
 */
public class DslWriterException(
    message: String,
    public val path: String,
    cause: Throwable? = null,
) : RuntimeException("$message (at $path)", cause)
