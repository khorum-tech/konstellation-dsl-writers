package org.khorum.oss.konstellation.writer.yaml

import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import kotlin.test.assertEquals

/** Reads YAML back with a YAML 1.2 reader and a YAML 1.1 reader. */
object YamlReaders {
    fun yaml12(text: String): Any? = Load(LoadSettings.builder().build()).loadFromString(text)

    fun yaml11(text: String): Any? = Yaml(SafeConstructor(LoaderOptions())).load(text)

    /** Both readers must read [text] back as [expected]. */
    fun assertReadsAs(expected: Any?, text: String) {
        assertEquals(normalize(expected), normalize(yaml12(text)), "YAML 1.2 reader, text:\n$text")
        assertEquals(normalize(expected), normalize(yaml11(text)), "YAML 1.1 reader, text:\n$text")
    }

    /** Numbers compared by value, so 1 (Int) matches 1 (Long). */
    private fun normalize(value: Any?): Any? = when (value) {
        is Map<*, *> -> value.entries.associate { (k, v) -> normalize(k) to normalize(v) }
        is Iterable<*> -> value.map(::normalize)
        is Double, is Float -> (value as Number).toDouble()
        is java.math.BigDecimal -> value.toDouble()
        is Number -> value.toLong()
        else -> value
    }
}
