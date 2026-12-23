rootProject.name = "konstellation-dsl-writers"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

// Every writer module is published under org.khorum.oss as konstellation-<module>, with the
// shared VERSION (yaml-dsl-writer is org.khorum.oss:konstellation-yaml-dsl-writer).
include(
    "dsl-writer-core",
    "yaml-dsl-writer",
)
