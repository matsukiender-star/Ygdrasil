rootProject.name = "Ygdrasil"

// Espejo de Maven Central de Tencent primero: en esta PC Maven Central baja a ~100 KB/s y el espejo a ~2 MB/s.
// Maven Central queda de respaldo. En GitHub Actions (CI) no se usa el espejo.
val mirror = "https://mirrors.cloud.tencent.com/nexus/repository/maven-public/"

pluginManagement {
    repositories {
        if (System.getenv("CI") == null) maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        if (System.getenv("CI") == null) maven(mirror)
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

include(":app:shared", ":app:desktop", ":app:android")
