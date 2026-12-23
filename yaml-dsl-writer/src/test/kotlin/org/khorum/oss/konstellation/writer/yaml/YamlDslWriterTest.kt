package org.khorum.oss.konstellation.writer.yaml

import org.khorum.oss.konstellation.writer.DslWriter
import org.khorum.oss.konstellation.writer.ListNode
import org.khorum.oss.konstellation.writer.MapNode
import org.khorum.oss.konstellation.writer.NodeAdapter
import org.khorum.oss.konstellation.writer.NumberNode
import org.khorum.oss.konstellation.writer.PropertyNaming
import org.khorum.oss.konstellation.writer.StringNode
import org.khorum.oss.konstellation.writer.WriterName
import org.khorum.oss.konstellation.writer.yaml.YamlReaders.assertReadsAs
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class YamlDslWriterTest {

    enum class Trigger { push, pull_request }

    data class Step(
        val name: String? = null,
        val uses: String? = null,
        val run: String? = null,
        val with: Map<String, Any?> = emptyMap(),
    )

    data class Job(
        val runsOn: String,
        val timeoutMinutes: Int? = null,
        val env: Map<String, String> = emptyMap(),
        val steps: List<Step>,
    )

    data class Workflow(
        val name: String,
        @WriterName("on") val triggers: List<Trigger>,
        val jobs: Map<String, Job>,
    )

    private val workflow = Workflow(
        name = "PR Tests",
        triggers = listOf(Trigger.push, Trigger.pull_request),
        jobs = mapOf(
            "build" to Job(
                runsOn = "ubuntu-latest",
                timeoutMinutes = 10,
                env = mapOf("GRADLE_OPTS" to "-Xmx2g"),
                steps = listOf(
                    Step(uses = "actions/checkout@v4", with = mapOf("fetch-depth" to 0)),
                    Step(name = "Test", run = "./gradlew test\n./gradlew detekt\n"),
                ),
            ),
        ),
    )

    @Test
    fun `writes a nested object in block style`() {
        val yaml = workflow.toYaml {
            propertyNaming = PropertyNaming.KEBAB_CASE
            includeEmptyProperties = false
            quoteYaml11Words = false
        }
        assertEquals(
            """
            name: PR Tests
            on:
              - push
              - pull_request
            jobs:
              build:
                runs-on: ubuntu-latest
                timeout-minutes: 10
                env:
                  GRADLE_OPTS: -Xmx2g
                steps:
                  - uses: actions/checkout@v4
                    with:
                      fetch-depth: 0
                  - name: Test
                    run: |
                      ./gradlew test
                      ./gradlew detekt
            """.trimIndent() + "\n",
            yaml,
        )
        assertEquals(
            mapOf(
                "name" to "PR Tests",
                "on" to listOf("push", "pull_request"),
                "jobs" to mapOf(
                    "build" to mapOf(
                        "runs-on" to "ubuntu-latest",
                        "timeout-minutes" to 10,
                        "env" to mapOf("GRADLE_OPTS" to "-Xmx2g"),
                        "steps" to listOf(
                            mapOf("uses" to "actions/checkout@v4", "with" to mapOf("fetch-depth" to 0)),
                            mapOf("name" to "Test", "run" to "./gradlew test\n./gradlew detekt\n"),
                        ),
                    ),
                ),
            ),
            YamlReaders.yaml12(yaml),
        )
        // With the default settings the on key is quoted, so YAML 1.1 readers read it as text too.
        assertEquals(true, workflow.toYaml().lines().contains("'on':"))
        assertReadsAs(
            YamlReaders.yaml12(yaml),
            workflow.toYaml {
                propertyNaming = PropertyNaming.KEBAB_CASE
                includeEmptyProperties = false
            },
        )
    }

    @Test
    fun `indent and sequence indentation are configurable`() {
        val value = mapOf("a" to mapOf("b" to listOf(1, mapOf("c" to 2, "d" to 3))))
        val yaml = value.toYaml {
            indent = 4
            indentSequences = false
        }
        assertEquals(
            """
            a:
                b:
                - 1
                - c: 2
                  d: 3
            """.trimIndent() + "\n",
            yaml,
        )
        assertReadsAs(value, yaml)
    }

    @Test
    fun `nested lists, empty collections, nulls and scalars`() {
        val value = linkedMapOf(
            "matrix" to listOf(listOf(1, 2), listOf<Int>(), listOf(listOf("deep"))),
            "emptyMap" to emptyMap<String, Any>(),
            "emptyList" to emptyList<Any>(),
            "nothing" to null,
            "flag" to false,
            "ratio" to 0.25,
            "big" to 1.0e20,
            "tiny" to 1.0e-7,
            "notANumber" to Double.NaN,
            "infinite" to Double.POSITIVE_INFINITY,
            "negativeInfinite" to Float.NEGATIVE_INFINITY,
            "money" to java.math.BigDecimal("12.50"),
            "long" to Long.MAX_VALUE,
        )
        val yaml = value.toYaml()
        assertEquals(
            """
            matrix:
              - - 1
                - 2
              - []
              - - - deep
            emptyMap: {}
            emptyList: []
            nothing: null
            flag: false
            ratio: 0.25
            big: 1.0E+20
            tiny: 1.0E-7
            notANumber: .nan
            infinite: .inf
            negativeInfinite: -.inf
            money: 12.50
            long: 9223372036854775807
            """.trimIndent() + "\n",
            yaml,
        )
        val readBack = YamlReaders.yaml12(yaml) as Map<*, *>
        assertEquals(listOf(listOf(1, 2), listOf<Int>(), listOf(listOf("deep"))), readBack["matrix"])
        assertEquals(1.0e20, readBack["big"])
        assertEquals(1.0e-7, readBack["tiny"])
        assertEquals(true, (readBack["notANumber"] as Double).isNaN())
        assertEquals(Double.NEGATIVE_INFINITY, readBack["negativeInfinite"])
        assertEquals(1.0e20, (YamlReaders.yaml11(yaml) as Map<*, *>)["big"])
    }

    @Test
    fun `root scalars, lists and empty values`() {
        assertEquals("hello\n", "hello".toYaml())
        assertEquals("null\n", null.toYaml())
        assertEquals("'42'\n", "42".toYaml())
        assertEquals("42\n", 42.toYaml())
        assertEquals("{}\n", emptyMap<String, Any>().toYaml())
        assertEquals("[]\n", emptyList<Any>().toYaml())
        assertEquals("- a\n- b\n", listOf("a", "b").toYaml())
        assertEquals("- a: 1\n  b: 2\n", listOf(mapOf("a" to 1, "b" to 2)).toYaml())
        assertEquals("|-\n  one\n  two\n", "one\ntwo".toYaml())
        assertReadsAs("one\ntwo", "one\ntwo".toYaml())
    }

    @Test
    fun `document start marker`() {
        assertEquals("---\na: 1\n", mapOf("a" to 1).toYaml { documentStart = true })
        assertEquals("---\n|\n  x\n  ---\n", "x\n---\n".toYaml { documentStart = true })
        assertReadsAs("x\n---\n", "x\n---\n".toYaml())
    }

    @Test
    fun `multi-line text as blocks or quoted lines`() {
        val cases = mapOf(
            "keep" to "line one\nline two\n",
            "strip" to "line one\nline two",
            "blankInside" to "a\n\n  indented\nb",
            "leadingBlank" to "\nafter a blank",
            "tabs" to "a\tb\n\tc",
            "trailingSpaces" to "a  \nb  ",
            "manyTrailing" to "a\n\n",
            "leadingSpace" to "  indented first\nline",
            "carriageReturn" to "a\r\nb",
            "onlyBreaks" to "\n\n",
            "lookLikeYaml" to "key: value\n- item\n# not a comment\n",
        )
        val blocks = cases.toYaml()
        assertReadsAs(cases, blocks)
        val flow = cases.toYaml { literalBlockStrings = false }
        assertReadsAs(cases, flow)
        assertEquals(
            """
            keep: |
              line one
              line two
            strip: |-
              line one
              line two
            """.trimIndent(),
            blocks.lines().take(6).joinToString("\n"),
        )
        assertEquals("keep: \"line one\\nline two\\n\"", flow.lines().first())
    }

    @Test
    fun `text that YAML would read as something else is quoted`() {
        val tricky = listOf(
            "", " ", "true", "False", "NULL", "~", "null", "yes", "No", "on", "OFF", "y", "N",
            "42", "-7", "+3", "3.14", ".5", "1e10", "0x1F", "0o17", "0b101", ".inf", "-.Inf", ".NaN",
            "1.2.3", "12:30", "2026-12-23", "2026-12-23T10:00:00Z", "1_000",
            "- item", "-", "--flag", "-v", "?", "? key", ":", ":colon", "key: value", "ends with:",
            "a # comment", "a#b", "#hash", "&anchor", "*alias", "!tag", "|pipe", ">fold", "'single'",
            "\"double\"", "%percent", "@at", "`tick`", "{brace}", "[bracket]", ",comma", "---", "...",
            "--- x", "... x", " leading", "trailing ", "tab\tinside", "=", "<<",
            "it's", "quote\"inside", "back\\slash", "control\u0001char", "bell\u0007", "nel\u0085x",
            "ls\u2028x", "bom\ufeffx", "emoji \uD83D\uDE80", "ünïcödé", "日本語", "http://example.com/a?b=c#frag",
            "\${{ secrets.TOKEN }}", "a: b: c", "a :b", "C:\\path", "100%", "x=1", "plain text",
        )
        val value = tricky.associateWith { it }
        val yaml = value.toYaml()
        assertReadsAs(value, yaml)
        assertReadsAs(tricky, tricky.toYaml())
    }

    @Test
    fun `plain text stays plain`() {
        val plain = listOf(
            "ubuntu-latest", "actions/checkout@v4", "-Xmx2g", "--flag", "v1.2.3", "PR Tests",
            "a#b", "x=1", "\${{ secrets.TOKEN }}", "http://example.com/a?b=c#frag", "emoji \uD83D\uDE80",
        )
        assertEquals(plain.joinToString("") { "- $it\n" }, plain.toYaml())
    }

    @Test
    fun `quoting style follows the text`() {
        assertEquals("- 'yes'\n- 'it''s: here'\n- \"bell\\a\"\n".replace("\\a", "\\u0007"), listOf("yes", "it's: here", "bell\u0007").toYaml())
        assertEquals("- \"a\\r\\nb\"\n", listOf("a\r\nb").toYaml())
    }

    @Test
    fun `YAML 1_1 words are quoted unless turned off`() {
        val value = mapOf("on" to "yes", "y" to "n")
        assertEquals("'on': 'yes'\n'y': 'n'\n", value.toYaml())
        assertReadsAs(value, value.toYaml())
        assertEquals("on: yes\ny: n\n", value.toYaml { quoteYaml11Words = false })
        assertEquals(value, YamlReaders.yaml12(value.toYaml { quoteYaml11Words = false }))
        assertEquals(mapOf("on" to "yes", "y" to "n"), YamlReaders.yaml12(value.toYaml()))
        assertEquals("yes", (YamlReaders.yaml11(value.toYaml()) as Map<*, *>).values.first())
    }

    @Test
    fun `keys are quoted when needed`() {
        val value = linkedMapOf(
            "true" to 1, "42" to 2, "" to 3, "a: b" to 4, "multi\nline" to 5, "- dash" to 6, "#hash" to 7,
        )
        val yaml = value.toYaml()
        assertEquals(
            "'true': 1\n'42': 2\n'': 3\n'a: b': 4\n\"multi\\nline\": 5\n'- dash': 6\n'#hash': 7\n",
            yaml,
        )
        assertReadsAs(value, yaml)
    }

    @Test
    fun `adapters and nodes built by hand`() {
        val minutes = NodeAdapter.forType<Duration> { value, _ -> NumberNode(value.toMinutes()) }
        val yaml = mapOf("timeout" to Duration.ofHours(2)).toYaml { adapter(minutes) }
        assertEquals("timeout: 120\n", yaml)

        val node = MapNode("list" to ListNode(StringNode("a"), MapNode("b" to NumberNode(1))))
        assertEquals("list:\n  - a\n  - b: 1\n", YamlDslWriter().writeNode(node))
    }

    @Test
    fun `null properties and private properties follow the mapping settings`() {
        data class Settings(val name: String, val description: String? = null, private val secret: String = "s")
        assertEquals("name: app\nsecret: s\n", Settings("app").toYaml())
        assertEquals(
            "name: app\ndescription: null\n",
            Settings("app").toYaml {
                includeNullProperties = true
                includePrivateProperties = false
            },
        )
    }

    @Test
    fun `writes through the shared DslWriter interface`() {
        val writer: DslWriter = yamlDslWriter { indent = 3 }
        val out = StringBuilder()
        writer.write(mapOf("a" to mapOf("b" to 1)), out)
        assertEquals("a:\n   b: 1\n", out.toString())
        assertEquals(writer.write(mapOf("a" to mapOf("b" to 1))), out.toString())
    }

    @Test
    fun `indent must be 2 to 9`() {
        assertFailsWith<IllegalArgumentException> { yamlDslWriter { indent = 1 } }
        assertFailsWith<IllegalArgumentException> { YamlWriterConfig(indent = 10) }
    }

    @Test
    fun `a literal block at the root is indented so its lines can't end the document`() {
        val text = "---\n...\nend"
        val yaml = text.toYaml()
        assertEquals("|-\n  ---\n  ...\n  end\n", yaml)
        assertReadsAs(text, yaml)
    }
}
