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

rootProject.name = "FeedEradicator"

include(":app")
include(":core:rules")
include(":core:accessibility")
include(":core:overlay")
include(":core:data")
include(":core:schedule")
include(":core:unlock")
include(":core:strict")
include(":feature:onboarding")
include(":feature:home")
include(":feature:settings")
include(":feature:stats")
