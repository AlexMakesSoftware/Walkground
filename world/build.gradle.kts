import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-test-fixtures`
    id("com.android.lint")
}

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_1_8
        // Without this, code could use parts of newer Java that Android 8 doesn't have, and crash there.
        freeCompilerArgs.add("-Xjdk-release=1.8")
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

// The same name as in the app, so that one command from the root runs both modules' tests.
tasks.register("testDebugUnitTest") {
    group = "verification"
    description = "Runs this module's unit tests."
    dependsOn(tasks.test)
}
