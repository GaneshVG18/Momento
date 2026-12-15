// MEMENTO — Gradle settings.
//
// The build has two modules:
//   :core  pure Kotlin/JVM domain logic (life maths, message rotation, reminder planning,
//          settings codec). No Android dependency, so it builds and tests anywhere.
//   :app   the Android application, widgets and platform integrations.
//
// Pass -Pmemento.coreOnly=true to build only :core (used where Google's Maven
// repository is unreachable, e.g. a restricted sandbox).
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        if (providers.gradleProperty("memento.coreOnly").orNull != "true") google()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        if (providers.gradleProperty("memento.coreOnly").orNull != "true") google()
    }
}

rootProject.name = "memento"
include(":core")
if (providers.gradleProperty("memento.coreOnly").orNull != "true") include(":app")
