pluginManagement {
    repositories {
        google()
        gradlePluginPortal()
    }
}

@file:Suppress("ktlint:standard:property-naming")
val TRANSLATIONS_ONLY: String? by settings

if (TRANSLATIONS_ONLY.isNullOrBlank()) {
    include(":app")
    include(":mosh")

    // Build termlib from the checked-out submodule instead of the published AAR.
    includeBuild("termlib") {
        dependencySubstitution {
            substitute(module("org.connectbot:termlib")).using(project(":lib"))
        }
    }
}
include(":translations")
