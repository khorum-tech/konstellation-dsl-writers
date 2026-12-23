rootProject.name = "konstellation-dsl-writers"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

// Every writer module is published under org.khorum.oss.konstellation with the shared VERSION.
include(
    "dsl-writer-core",
    "yaml-dsl-writer",
)
