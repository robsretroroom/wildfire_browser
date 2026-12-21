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
        // GeckoView, Firefox's engine as a ready-made library
        maven("https://maven.mozilla.org/maven2/")
    }
}

rootProject.name = "Wildfire"
include(":app")
