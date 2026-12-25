pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "Eizo"

include(":app")
include(":sharedutils")
include(":commons-io-2.8.0")
include(":j2v8")
include(":mediaserviceinterfaces")
include(":youtubeapi")

project(":sharedutils").projectDir = file("third_party/SharedModules/sharedutils")
project(":commons-io-2.8.0").projectDir = file("third_party/SharedModules/commons-io-2.8.0")
project(":j2v8").projectDir = file("third_party/SharedModules/j2v8")
project(":mediaserviceinterfaces").projectDir = file("third_party/MediaServiceCore/mediaserviceinterfaces")
project(":youtubeapi").projectDir = file("third_party/MediaServiceCore/youtubeapi")
