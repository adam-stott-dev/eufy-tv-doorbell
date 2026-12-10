pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // The in-app updater library, built from its GitHub tags.
        maven("https://jitpack.io") { content { includeGroup("com.github.adam-stott-dev") } }
    }
}
rootProject.name = "eufy-tv-doorbell"
include(":app")
