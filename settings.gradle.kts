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
        // Tesseract4Android از طریق JitPack منتشر می‌شود
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "PersianOCRManager"
include(":app")
