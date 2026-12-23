package org.khorum.oss.konstellation.writer

import java.math.BigInteger
import java.util.IdentityHashMap
import kotlin.reflect.KProperty1
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.primaryConstructor

/**
 * Turns any value into a [DslNode] tree, following [mapping].
 *
 * Built-in rules, after the [NodeMapping.adapters]:
 * - `null` is [NullNode], and a [DslNode] is kept as it is.
 * - Strings and chars are [StringNode], booleans [BooleanNode], numbers (unsigned ones too)
 *   [NumberNode], and enum constants the [StringNode] of their name.
 * - Maps are [MapNode] with each key's text (an enum key's name); lists, sets, sequences and
 *   arrays are [ListNode].
 * - A Kotlin class of your own, such as a Konstellation `@GeneratedDsl` data class, is a [MapNode]
 *   of its primary constructor properties in their declared order. A value class writes its
 *   one value. A class with no primary constructor writes its public properties by name.
 * - Anything else from the JDK or the Kotlin standard library (`UUID`, `URI`, `LocalDate`,
 *   `Duration`, ...) is the [StringNode] of its `toString()`.
 *
 * A value that contains itself throws [DslWriterException].
 */
public class DslNodeMapper(public val mapping: NodeMapping = NodeMapping()) {

    /** Maps [value] to a node tree. */
    public fun toNode(value: Any?): DslNode = map(value, Path.ROOT, IdentityHashMap())

    private fun map(value: Any?, path: Path, inProgress: IdentityHashMap<Any, Unit>): DslNode {
        if (value == null) return NullNode
        if (value is DslNode) return value
        for (adapter in mapping.adapters) {
            adapter.toNode(value, this)?.let { return it }
        }
        return scalarOrNull(value) ?: guarded(value, path, inProgress) { mapContainer(value, path, inProgress) }
    }

    private fun scalarOrNull(value: Any): DslNode? = when (value) {
        is String -> StringNode(value)
        is Char -> StringNode(value.toString())
        is CharSequence -> StringNode(value.toString())
        is Boolean -> BooleanNode(value)
        is Number -> NumberNode(value)
        is UByte -> NumberNode(value.toInt())
        is UShort -> NumberNode(value.toInt())
        is UInt -> NumberNode(value.toLong())
        is ULong -> NumberNode(BigInteger(value.toString()))
        is Enum<*> -> StringNode(value.name)
        else -> null
    }

    private inline fun guarded(
        value: Any,
        path: Path,
        inProgress: IdentityHashMap<Any, Unit>,
        block: () -> DslNode,
    ): DslNode {
        if (inProgress.containsKey(value)) {
            throw DslWriterException("The value refers back to itself", path.toString())
        }
        inProgress[value] = Unit
        try {
            return block()
        } finally {
            inProgress.remove(value)
        }
    }

    private fun mapContainer(value: Any, path: Path, inProgress: IdentityHashMap<Any, Unit>): DslNode =
        when (value) {
            is Map<*, *> -> MapNode(
                value.entries.associateTo(LinkedHashMap()) { (key, item) ->
                    val name = keyText(key)
                    name to map(item, path.key(name), inProgress)
                }
            )
            is Iterable<*> -> list(value.asSequence(), path, inProgress)
            is Sequence<*> -> list(value, path, inProgress)
            is Array<*> -> list(value.asSequence(), path, inProgress)
            is IntArray -> list(value.asSequence(), path, inProgress)
            is LongArray -> list(value.asSequence(), path, inProgress)
            is ShortArray -> list(value.asSequence(), path, inProgress)
            is ByteArray -> list(value.asSequence(), path, inProgress)
            is DoubleArray -> list(value.asSequence(), path, inProgress)
            is FloatArray -> list(value.asSequence(), path, inProgress)
            is BooleanArray -> list(value.asSequence(), path, inProgress)
            is CharArray -> list(value.asSequence(), path, inProgress)
            else -> mapObject(value, path, inProgress)
        }

    private fun list(items: Sequence<*>, path: Path, inProgress: IdentityHashMap<Any, Unit>): ListNode =
        ListNode(items.mapIndexed { i, item -> map(item, path.index(i), inProgress) }.toList())

    private fun mapObject(value: Any, path: Path, inProgress: IdentityHashMap<Any, Unit>): DslNode {
        val type = value::class
        if (type.isPlatformType()) return StringNode(value.toString())

        if (type.isValue) {
            val innerName = type.primaryConstructor?.parameters?.singleOrNull()?.name
            val inner = type.writableProperties(includePrivate = true).firstOrNull { it.name == innerName }
            if (inner != null) return map(inner.readFrom(value), path, inProgress)
        }

        val entries = type.writableProperties(mapping.includePrivateProperties)
            .filter { it.findAnnotation<WriterIgnore>() == null }
            .mapNotNull { property -> propertyEntry(property, value, path, inProgress) }
        return MapNode(entries.toMap(LinkedHashMap()))
    }

    private fun propertyEntry(
        property: KProperty1<Any, *>,
        owner: Any,
        path: Path,
        inProgress: IdentityHashMap<Any, Unit>,
    ): Pair<String, DslNode>? {
        val propertyValue = property.readFrom(owner)
        if (propertyValue == null && !mapping.includeNullProperties) return null
        val key = property.findAnnotation<WriterName>()?.value ?: mapping.propertyNaming.keyFor(property.name)
        val node = map(propertyValue, path.key(key), inProgress)
        val skipEmpty = !mapping.includeEmptyProperties && node.isEmptyContainer()
        return if (skipEmpty) null else key to node
    }

    /** Where a value sits in the tree, for error messages. */
    private class Path private constructor(private val parent: Path?, private val segment: String) {
        fun key(name: String) = Path(this, if (parent == null && segment.isEmpty()) name else ".$name")
        fun index(i: Int) = Path(this, "[$i]")
        override fun toString(): String {
            val parts = generateSequence(this) { it.parent }.map { it.segment }.toList().asReversed()
            return parts.joinToString("").ifEmpty { "<root>" }
        }

        companion object {
            val ROOT = Path(null, "")
        }
    }
}
