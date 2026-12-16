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
        maven("https://jitpack.io") {
            content { includeGroupByRegex("(com[.]github[.]adaptech-cz|cz[.]adaptech)([.].*)?") }
        }
    }
}

rootProject.name = "gap-pdf"
include(":app", ":pdf-engine")
