plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.alexmakessoftware.walkground"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "io.github.alexmakessoftware.walkground"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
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
