package org.khorum.oss.konstellation.writer

/**
 * Settings for turning objects into [DslNode]s. Every format writer takes these.
 *
 * @property propertyNaming how property names become keys (not map keys).
 * @property includeNullProperties whether a property that is `null` is written as a null value.
 * By default it is left out, the way a Konstellation builder leaves an unset optional property.
 * Nulls inside lists and maps are always kept.
 * @property includeEmptyProperties whether a property holding an empty list, set, array or map is
 * written (as `[]` or `{}`). Empty collections inside lists and maps are always kept.
 * @property includePrivateProperties whether private constructor properties are written. They
 * are by default, because a Konstellation `@PrivateDslProperty` only hides the builder's setter,
 * and the value is still part of the object.
 * @property adapters custom rules, tried in order before the built-in ones.
 */
public data class NodeMapping(
    val propertyNaming: PropertyNaming = PropertyNaming.AS_IS,
    val includeNullProperties: Boolean = false,
    val includeEmptyProperties: Boolean = true,
    val includePrivateProperties: Boolean = true,
    val adapters: List<NodeAdapter> = emptyList(),
)
