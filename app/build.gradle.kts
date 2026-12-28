plugins {
    id("com.android.application")
}

val systemTestTask = "systemTest"
val systemTestCategory = "io.github.alexmakessoftware.walkground.SystemTest"

android {
    namespace = "io.github.alexmakessoftware.walkground"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "io.github.alexmakessoftware.walkground"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }

    lint {
        warningsAsErrors = true
        checkDependencies = true
        // These fail an unchanged build whenever something newer is released. Versions are chosen by hand.
        disable += listOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable", "OldTargetApi")
    }
}

dependencies {
    implementation(project(":world"))
    testImplementation(testFixtures(project(":world")))
    testImplementation("junit:junit:4.13.2")
}

tasks.withType<Test>().configureEach {
    useJUnit {
        if (name == systemTestTask) includeCategories(systemTestCategory) else excludeCategories(systemTestCategory)
    }
}

// The Android plugin only makes its unit test task once the project has been evaluated.
afterEvaluate {
    val unitTests = tasks.getByName<Test>("testDebugUnitTest")
    tasks.register<Test>(systemTestTask) {
        group = "verification"
        description = "Runs the wide checks over many worlds."
        testClassesDirs = unitTests.testClassesDirs
        classpath = unitTests.classpath
    }
}
