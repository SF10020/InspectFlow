// =====================================================================
// Build de Gradle en la RAÍZ del repositorio.
// Permite abrir la carpeta InspectFlow/ completa en Android Studio.
// El módulo de la app vive en android/app (también puede abrirse android/ por separado).
// El backend (Maven) y deploy/ no forman parte de este build.
// =====================================================================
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
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "InspectFlow"

include(":app")
project(":app").projectDir = file("android/app")
