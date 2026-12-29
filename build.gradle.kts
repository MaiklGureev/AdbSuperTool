import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.gradle.api.tasks.bundling.Compression

plugins {
    kotlin("jvm") version "2.1.21"
    kotlin("plugin.compose") version "2.1.21"
    id("org.jetbrains.compose") version "1.8.2"
}

repositories {
    google()
    mavenCentral()
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    implementation("net.java.dev.jna:jna:5.15.0")
    testImplementation(kotlin("test"))
}

version = "1.2.0"

tasks.processResources {
    from("LICENSE")
    filesMatching("app.properties") {
        expand("version" to project.version)
    }
}

compose.desktop {
    application {
        mainClass = "ru.gureev.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb)
            packageName = "AdbSuperTool"
            packageVersion = project.version.toString()
            licenseFile.set(project.file("LICENSE"))
            modules("java.logging", "java.prefs", "jdk.crypto.ec")
            windows {
                iconFile.set(project.file("packaging/app-icon.ico"))
                menu = true
                shortcut = true
                upgradeUuid = "874917ca-e786-497c-9e03-bc84bdb74b45"
            }
            linux {
                iconFile.set(project.file("src/main/resources/app-icon.png"))
            }
        }
    }
}

val appImage = layout.buildDirectory.dir("compose/binaries/main/app/AdbSuperTool")
val archiveOutput = layout.buildDirectory.dir("distributions")
val onWindows = System.getProperty("os.name").startsWith("Windows")

if (onWindows) {
    tasks.register<Zip>("packagePortable") {
        dependsOn("createDistributable")
        archiveFileName.set("AdbSuperTool-$version-windows-x64-portable.zip")
        destinationDirectory.set(archiveOutput)
        into("AdbSuperTool") {
            from(appImage)
            from("packaging/portable.marker")
            from("LICENSE")
        }
    }
} else if (System.getProperty("os.name").startsWith("Linux")) {
    tasks.register<Tar>("packagePortable") {
        dependsOn("createDistributable")
        compression = Compression.GZIP
        archiveFileName.set("AdbSuperTool-$version-linux-x64-portable.tar.gz")
        destinationDirectory.set(archiveOutput)
        into("AdbSuperTool") {
            from(appImage)
            from("packaging/portable.marker")
            from("LICENSE")
        }
    }
}
