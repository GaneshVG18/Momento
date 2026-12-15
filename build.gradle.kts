// Root build. Plugins are put on one shared classpath here so the Kotlin and Android
// Gradle plugins load in the same classloader (avoids "plugin loaded multiple times").
buildscript {
    val coreOnly = providers.gradleProperty("memento.coreOnly").orNull == "true"
    repositories {
        mavenCentral()
        gradlePluginPortal()
        if (!coreOnly) google()
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:${Versions.KOTLIN}")
        if (!coreOnly) {
            classpath("com.android.tools.build:gradle:${Versions.AGP}")
            classpath("org.jetbrains.kotlin:compose-compiler-gradle-plugin:${Versions.KOTLIN}")
            classpath("io.github.takahirom.roborazzi:roborazzi-gradle-plugin:${Versions.ROBORAZZI}")
        }
    }
}
