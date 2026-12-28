import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-test-fixtures`
    id("com.android.lint")
}

val systemTestTask = "systemTest"
val systemTestCategory = "io.github.alexmakessoftware.walkground.SystemTest"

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

tasks.withType<Test>().configureEach {
    useJUnit {
        if (name == systemTestTask) includeCategories(systemTestCategory) else excludeCategories(systemTestCategory)
    }
}

// The same names as in the app, so that one command from the root runs both modules' tests.
tasks.register("testDebugUnitTest") {
    group = "verification"
    description = "Runs this module's unit tests."
    dependsOn(tasks.test)
}

tasks.register<Test>(systemTestTask) {
    group = "verification"
    description = "Runs the wide checks over many worlds."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
}
