package org.khorum.oss.konstellation.writer

/**
 * Writes this property under [value] instead of its name, ahead of any [PropertyNaming].
 *
 * Konstellation's own annotations are only seen at compile time, so the writers have their own,
 * read at runtime.
 *
 * ```kotlin
 * data class Job(
 *     @WriterName("runs-on") val runsOn: String,
 * )
 * ```
 */
@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
public annotation class WriterName(val value: String)

/** Leaves this property out of the written output. */
@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
public annotation class WriterIgnore
