import org.jetbrains.dokka.gradle.DokkaExtension

// dsl-writer-core is shaded in: its classes go inside this jar (and its sources into the sources
// and javadoc jars), so the published POM has no core dependency to support. compileOnly keeps
// it off the POM; kotlin-reflect, which core needs at runtime, is a normal dependency here.
val core = project(":dsl-writer-core")

dependencies {
    "compileOnly"(core)
    "implementation"(rootProject.libs.kotlin.reflect)

    "testImplementation"(core)
    "testImplementation"(rootProject.libs.snakeyaml.engine)
    "testImplementation"(rootProject.libs.snakeyaml)
}

val coreMain = core.extensions.getByType<SourceSetContainer>().named("main")

tasks.named<Jar>("jar") {
    from(coreMain.map { it.output })
}

// The sources jar task comes from the publishing plugin, configured once it exists.
tasks.matching { it.name == "sourcesJar" }.configureEach {
    (this as Jar).from(coreMain.map { it.allSource })
}

extensions.configure<DokkaExtension> {
    dokkaSourceSets.named("main") {
        sourceRoots.from(core.file("src/main/kotlin"))
    }
}
