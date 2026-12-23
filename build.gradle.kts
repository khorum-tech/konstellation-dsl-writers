import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinJvm
import com.vanniktech.maven.publish.MavenPublishBaseExtension
import com.vanniktech.maven.publish.SourcesJar
import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import org.jetbrains.dokka.gradle.DokkaExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

buildscript {
    dependencies {
        constraints {
            // Kover's coverage reporter still pulls freemarker 2.3.32, which has a known
            // vulnerability; this lifts it to the fixed version from the version catalog.
            classpath(libs.freemarker)
        }
    }
}

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.dokka) apply false
    alias(libs.plugins.dokka.javadoc) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover)
    alias(libs.plugins.maven.publish) apply false
}

// -Psnapshot=true publishes VERSION-SNAPSHOT to the Central Portal snapshot repository.
val isSnapshot = providers.gradleProperty("snapshot").orNull == "true"
val writersVersion = file("VERSION").readText().trim() + if (isSnapshot) "-SNAPSHOT" else ""

// Maven Local is for local development only (for example, trying an unreleased Konstellation
// build). Turn it on with -PuseMavenLocal=true. It only serves org.khorum artifacts, so nothing
// else can be swapped in from ~/.m2.
val useMavenLocal = providers.gradleProperty("useMavenLocal").map { it.toBoolean() }.getOrElse(false)

// The writer libraries published to Maven Central. dsl-writer-core is not published: each writer
// carries its classes inside its own jar (see the writer's build file), so there is no core
// artifact to support.
val publishedModules = mapOf(
    "yaml-dsl-writer" to (
        "Konstellation YAML DSL Writer" to
            "Writes objects built with a Konstellation DSL as YAML."
        ),
)

allprojects {
    group = "org.khorum.oss"
    version = writersVersion

    repositories {
        if (useMavenLocal) {
            mavenLocal {
                content { includeGroupByRegex("org\\.khorum(\\..*)?") }
            }
        }
        mavenCentral()
    }
}

subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")
    apply(plugin = "org.jetbrains.dokka")
    apply(plugin = "io.gitlab.arturbosch.detekt")
    apply(plugin = "org.jetbrains.kotlinx.kover")

    val catalog = rootProject.libs

    extensions.configure<JavaPluginExtension> {
        toolchain {
            languageVersion = JavaLanguageVersion.of(21)
        }
    }

    extensions.configure<KotlinJvmProjectExtension> {
        // Consumers on an older Kotlin can only read classes compiled for their version or the
        // one after it, so the published classes and the kotlin-stdlib they pull in stay on
        // kotlin-consumer from the version catalog, whatever Kotlin version builds this project.
        val consumerKotlin = catalog.versions.kotlin.consumer.get()
        coreLibrariesVersion = consumerKotlin
        explicitApi()
        compilerOptions {
            apiVersion = KotlinVersion.fromVersion(consumerKotlin.substringBeforeLast('.'))
            languageVersion = KotlinVersion.fromVersion(consumerKotlin.substringBeforeLast('.'))
            freeCompilerArgs.addAll("-Xjsr305=strict")
        }
    }

    dependencies {
        "testImplementation"(kotlin("test"))
        "testImplementation"(catalog.junit.jupiter.api)
        "testImplementation"(catalog.junit.jupiter.params)
        "testRuntimeOnly"(catalog.junit.platform.launcher)
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }

    extensions.configure<DetektExtension> {
        buildUponDefaultConfig = true
        allRules = false
        config.setFrom(rootProject.file("detekt.yml"))
        source.setFrom("src/main/kotlin")
    }

    tasks.withType<Detekt>().configureEach {
        jvmTarget = JavaVersion.VERSION_21.majorVersion
        reports {
            html.required.set(true)
            xml.required.set(true)
            sarif.required.set(true)
            md.required.set(true)
        }
    }

    extensions.configure<DokkaExtension> {
        dokkaSourceSets.named("main") {
            skipDeprecated.set(true)
            jdkVersion.set(21)
            sourceLink {
                remoteUrl("https://github.com/violabs-josh/konstellation-dsl-writers/tree/main/${project.name}")
                remoteLineSuffix.set("#L")
                localDirectory.set(project.projectDir)
            }
        }
    }

    val (pomName, pomDescription) = publishedModules[project.name] ?: return@subprojects

    apply(plugin = "org.jetbrains.dokka-javadoc")
    apply(plugin = "com.vanniktech.maven.publish")

    extensions.configure<MavenPublishBaseExtension> {
        // Builds the -sources.jar and the Dokka -javadoc.jar that Maven Central requires.
        configure(
            KotlinJvm(
                javadocJar = JavadocJar.Dokka("dokkaGeneratePublicationJavadoc"),
                sourcesJar = SourcesJar.Sources(),
            )
        )

        // Artifacts go under org.khorum.oss, with konstellation in the name: konstellation-yaml-dsl-writer.
        coordinates("org.khorum.oss", "konstellation-${project.name}", project.version.toString())

        // Central Portal upload. Needs the mavenCentralUsername / mavenCentralPassword Gradle
        // properties (a Portal user token). `publishToMavenCentral` uploads and leaves the
        // deployment in the Portal for review; `publishAndReleaseToMavenCentral` also releases it.
        publishToMavenCentral()

        // Central requires signatures. Sign only when a key is supplied (CI passes it as
        // ORG_GRADLE_PROJECT_signingInMemoryKey), so publishToMavenLocal works without one.
        if (!providers.gradleProperty("signingInMemoryKey").orNull.isNullOrBlank()) {
            signAllPublications()
        }

        pom {
            name.set(pomName)
            description.set(pomDescription)
            url.set("https://github.com/violabs-josh/konstellation-dsl-writers")

            licenses {
                license {
                    name.set("MIT License")
                    url.set("https://opensource.org/licenses/MIT")
                }
            }

            developers {
                developer {
                    id.set("khorum-oss")
                    name.set("Khorum OSS Team")
                    email.set("khorum.oss@gmail.com")
                    organization.set("Khorum OSS")
                    organizationUrl.set("https://github.com/khorum-tech")
                }
            }

            scm {
                url.set("https://github.com/violabs-josh/konstellation-dsl-writers")
                connection.set("scm:git:https://github.com/violabs-josh/konstellation-dsl-writers.git")
                developerConnection.set("scm:git:ssh://git@github.com/violabs-josh/konstellation-dsl-writers.git")
            }
        }
    }
}

// One coverage report for the whole repository at build/reports/kover/report.xml, which is
// where the shared CI workflows look for it.
dependencies {
    subprojects.forEach { kover(project(it.path)) }
}
