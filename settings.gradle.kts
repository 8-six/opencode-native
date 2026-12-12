pluginManagement {
    includeBuild("build-logic")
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
    }
}

rootProject.name = "opencode-native"

include(
    ":app",
    ":core:common",
    ":core:model",
    ":core:network",
    ":core:datastore",
    ":core:data",
    ":core:designsystem",
    ":core:ui",
    ":feature:connect",
    ":feature:home",
    ":feature:session",
    ":feature:settings",
)
