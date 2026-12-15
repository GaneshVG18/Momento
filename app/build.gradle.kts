import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

// Release signing. Values come from environment variables or ~/.gradle/gradle.properties.
// See README "Signing". Without them the release APK is built unsigned (CI does this; the
// APK is signed afterwards with the private dev key, which is never committed).
val keystorePath = System.getenv("MEMENTO_KEYSTORE") ?: (findProperty("memento.keystore") as String?)
val keystorePassword = System.getenv("MEMENTO_KEYSTORE_PASSWORD") ?: (findProperty("memento.keystorePassword") as String?)
val keyAliasName = System.getenv("MEMENTO_KEY_ALIAS") ?: (findProperty("memento.keyAlias") as String?) ?: "memento"
val keyPassword = System.getenv("MEMENTO_KEY_PASSWORD") ?: (findProperty("memento.keyPassword") as String?) ?: keystorePassword

android {
    namespace = "app.memento"
    compileSdk = Versions.COMPILE_SDK

    defaultConfig {
        applicationId = "app.memento"
        minSdk = Versions.MIN_SDK
        targetSdk = Versions.TARGET_SDK
        versionCode = 4
        versionName = "1.3.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystorePath != null && keystorePassword != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = keystorePassword
                keyAlias = keyAliasName
                this.keyPassword = keyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.maxHeapSize = "4g"
            }
        }
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*")
    }

    lint {
        abortOnError = false
        warningsAsErrors = false
        disable += setOf("OldTargetApi", "GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable")
    }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

roborazzi { outputDir.set(file("src/test/screenshots")) }

dependencies {
    implementation(project(":core"))

    val composeBom = platform("androidx.compose:compose-bom:${Versions.COMPOSE_BOM}")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    implementation("androidx.core:core-ktx:${Versions.CORE_KTX}")
    implementation("androidx.activity:activity-compose:${Versions.ACTIVITY_COMPOSE}")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:${Versions.LIFECYCLE}")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:${Versions.LIFECYCLE}")
    implementation("androidx.datastore:datastore-preferences:${Versions.DATASTORE}")
    implementation("androidx.glance:glance-appwidget:${Versions.GLANCE}")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:${Versions.COROUTINES}")

    testImplementation("junit:junit:${Versions.JUNIT}")
    testImplementation("org.robolectric:robolectric:${Versions.ROBOLECTRIC}")
    testImplementation("androidx.test:core-ktx:${Versions.ANDROIDX_TEST_CORE}")
    testImplementation("androidx.test.ext:junit-ktx:${Versions.ANDROIDX_TEST_EXT}")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:${Versions.ROBORAZZI}")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:${Versions.ROBORAZZI}")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-junit-rule:${Versions.ROBORAZZI}")
    testImplementation("androidx.glance:glance-appwidget-testing:${Versions.GLANCE}")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:${Versions.COROUTINES}")
}
