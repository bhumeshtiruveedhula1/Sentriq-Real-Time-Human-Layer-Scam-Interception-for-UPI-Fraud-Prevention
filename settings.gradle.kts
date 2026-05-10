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
    }
}

rootProject.name = "UpiScamShield"
include(":app")
include(":core")
include(":data")
include(":domain")
include(":services")
include(":intelligence")
include(":features:dashboard")
include(":features:settings")
