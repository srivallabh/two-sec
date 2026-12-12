pluginManagement {
    repositories {
        google()
        // Google's mirror of Maven Central. Listed before mavenCentral() because Maven Central
        // sometimes answers CI with 429 Too Many Requests, which fails the build outright.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's mirror of Maven Central. Listed before mavenCentral() because Maven Central
        // sometimes answers CI with 429 Too Many Requests, which fails the build outright.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
rootProject.name = "two-sec"
include(":app")
include(":tv")
