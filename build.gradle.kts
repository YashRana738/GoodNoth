plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.android") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
}

tasks.register<Zip>("packageKsuModule") {
    dependsOn(":overlays:test:assembleRelease")
    archiveFileName = "ntweaks-ksu.zip"
    destinationDirectory = layout.buildDirectory
    from("ksu")
    from(project(":overlays:test").layout.buildDirectory.file("outputs/apk/release/test-release.apk")) {
        into("system/product/overlay/NTweaksTest")
        rename { "NTweaksTest.apk" }
    }
}
