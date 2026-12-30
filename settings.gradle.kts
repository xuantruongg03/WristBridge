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
        // Only this watch face comes from the public, versioned WristKit release.
        exclusiveContent {
            forRepository {
                ivy {
                    name = "Mochi"
                    url = uri("https://github.com/xuantruongg03/WristKit/releases/download")
                    patternLayout { artifact("mochi-[revision]/[artifact]-[revision].[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeModule("io.github.xuantruongg03", "Mochi-S5") }
        }
    }
}
rootProject.name = "WristBridge"
include(":app", ":protocol:xiaomi")
