package org.khorum.oss.konstellation.writer

import kotlin.reflect.KClass
import kotlin.reflect.KProperty1
import kotlin.reflect.KVisibility
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.isAccessible

private val PLATFORM_PACKAGES = listOf("java.", "javax.", "jdk.", "sun.", "kotlin.", "kotlinx.")

/** Classes from the JDK or the Kotlin standard library, and lambdas, are written as text. */
internal fun KClass<*>.isPlatformType(): Boolean {
    val name = java.name
    return PLATFORM_PACKAGES.any { name.startsWith(it) } || java.isSynthetic
}

/**
 * The properties to write: the primary constructor's properties in declared order, or, for a class
 * without them, its public properties by name. Private ones only when [includePrivate].
 */
internal fun KClass<*>.writableProperties(includePrivate: Boolean): List<KProperty1<Any, *>> {
    @Suppress("UNCHECKED_CAST")
    val all = memberProperties as Collection<KProperty1<Any, *>>
    val byName = all.associateBy { it.name }
    val constructorNames = primaryConstructor?.parameters?.mapNotNull { it.name }.orEmpty()
    val ordered = constructorNames.mapNotNull { byName[it] }
        .ifEmpty { all.filter { it.visibility == KVisibility.PUBLIC }.sortedBy { it.name } }
    return ordered.filter { includePrivate || it.visibility == KVisibility.PUBLIC }
}

internal fun KProperty1<Any, *>.readFrom(owner: Any): Any? {
    if (visibility != KVisibility.PUBLIC) isAccessible = true
    return get(owner)
}

internal fun keyText(key: Any?): String = when (key) {
    null -> "null"
    is Enum<*> -> key.name
    else -> key.toString()
}

internal fun DslNode.isEmptyContainer(): Boolean =
    (this is ListNode && items.isEmpty()) || (this is MapNode && entries.isEmpty())
