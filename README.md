# konstellation-dsl-writers

Writers that turn objects built with a [Konstellation](https://github.com/khorum-tech/konstellation-dsl)
DSL into standard text formats. Each format is its own library under `org.khorum.oss.konstellation`,
released together with one version.

| Library | Format |
|---|---|
| `org.khorum.oss.konstellation:yaml-dsl-writer` | YAML |

JSON, TOML, JSON Lines and others are planned as more modules in this repository.

## YAML

```kotlin
dependencies {
    implementation("org.khorum.oss.konstellation:yaml-dsl-writer:0.1.0")
}
```

```kotlin
@RootDsl
@GeneratedDsl
data class Job(
    val runsOn: String,
    val timeoutMinutes: Int? = null,
    val steps: List<Step>,
)

val job = job {
    runsOn = "ubuntu-latest"
    steps { /* ... */ }
}

val yaml = job.toYaml {
    propertyNaming = PropertyNaming.KEBAB_CASE
}
```

```yaml
runs-on: ubuntu-latest
steps:
  - name: Test
    run: |
      ./gradlew test
      ./gradlew detekt
```

The writer works on any object, not only Konstellation ones:

- A class of your own is written as a mapping of its primary constructor properties, in the order
  they are declared. Properties that are `null` are left out unless `includeNullProperties` is on.
- Lists, sets, sequences and arrays become `-` sequences; maps become mappings in their own order.
- Enums are written by name, value classes by their one value, and JDK or Kotlin types such as
  `UUID`, `LocalDate` or `URI` by their `toString()`.
- Text stays plain unless YAML would read it as something else (a number, `true`, `null`, a date,
  or `yes`/`no`/`on`/`off` for YAML 1.1 readers), in which case it is quoted. Multi-line text is a
  `|` block.
- Empty lists and maps are `[]` and `{}`; `includeEmptyProperties = false` leaves them out.

### Settings

```kotlin
val writer = yamlDslWriter {
    indent = 2                       // 2 to 9
    indentSequences = true           // "steps:" then "  - ..."; false lines "-" up with the key
    documentStart = false            // start with "---"
    literalBlockStrings = true       // false writes multi-line text as one "..." line
    quoteYaml11Words = true          // false leaves yes/no/on/off plain (YAML 1.2 readers)
    propertyNaming = PropertyNaming.AS_IS // or SNAKE_CASE, KEBAB_CASE, SCREAMING_SNAKE_CASE
    includeNullProperties = false
    includeEmptyProperties = true
    includePrivateProperties = true  // @PrivateDslProperty values are still part of the object
    adapter(NodeAdapter.forType<Duration> { value, _ -> NumberNode(value.toMinutes()) })
}

writer.write(job)                // String
writer.write(job, appendable)    // any Appendable
```

Konstellation's annotations are only seen at compile time, so the writers read their own at runtime:

```kotlin
data class Workflow(
    @WriterName("on") val triggers: List<String>,  // written under "on"
    @WriterIgnore val notes: String = "",           // left out
)
```

## Building

```bash
./gradlew build           # compile, detekt and tests
./gradlew koverXmlReport  # coverage for all modules at build/reports/kover/report.xml
./gradlew publishToMavenLocal
```

`dsl-writer-core` holds what every writer shares (the node tree, the object mapper, naming and the
annotations). It is not published: each writer library carries its classes inside its own jar.

## Releasing

Same flow as the other Konstellation libraries, through the shared workflows in
[khorum-tech/public-cicd](https://github.com/khorum-tech/public-cicd): run **Create Release** from
the Actions tab. It releases `VERSION` from `main`, and the tag, GitHub release and version bump
happen only once Maven Central serves every library. **Publish** (run by hand) tests the setup with
a dry run, a snapshot or an upload that isn't released.

## License

MIT
