pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://jfrog.takuad.com/artifactory/china_sdk")
            content {
                includeGroup("com.anythink.sdk")
                includeGroup("com.verbto.tools")
                includeGroup("com.smartdigimkttech.sdk")
            }
        }
    }
}
rootProject.name = "sud-gi-white-demo"
include(":app")
