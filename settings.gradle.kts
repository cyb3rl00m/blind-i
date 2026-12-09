pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "blind-i"

include(
    ":app",
    ":core:model",
    ":core:ui",
    ":core:database",
    ":core:device",
    ":core:apps",
    ":core:shizuku",
    ":core:dnsfilter",
    ":core:vault",
    ":core:flows",
    ":feature:dashboard",
    ":feature:privacy",
    ":feature:apps",
    ":feature:minimalist",
    ":feature:security",
    ":feature:vault",
    ":feature:settings",
    ":feature:onboarding",
)
