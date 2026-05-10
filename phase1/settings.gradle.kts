// Phase 1: Minimal single-module project
// Deliberately minimal dependencies - no Hilt, no Room, no complex DI
// Purpose: prove the thesis end-to-end on a real device

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "UpiScamShieldPhase1"
include(":app")
