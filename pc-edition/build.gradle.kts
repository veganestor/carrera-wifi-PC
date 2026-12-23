import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.2.10"
    kotlin("plugin.compose") version "2.2.10"
    kotlin("plugin.serialization") version "2.2.10"
    id("org.jetbrains.compose") version "1.10.0"
}

val pcAppCommercialName: String = providers.gradleProperty("pcAppCommercialName").orElse("Carrera WiFi – Edición PC").get()
val pcAppExecutableName: String = providers.gradleProperty("pcAppExecutableName").orElse("CarreraWiFiPC").get()
val pcAppVersion: String = providers.gradleProperty("pcAppVersion").orElse("1.0.0").get()
val pcAppPublisher: String = providers.gradleProperty("pcAppPublisher").orElse("Nestor Vega").get()
val pcAppCopyright: String = providers.gradleProperty("pcAppCopyright").orElse("Copyright (c) 2026 Nestor Vega - Carrera WiFi").get()
val pcAppDescription: String = providers.gradleProperty("pcAppDescription").orElse("Carrera WiFi - Edicion PC (16:9)").get()
val pcAppUpgradeUuid: String = providers.gradleProperty("pcAppUpgradeUuid").orElse("8E4B7C2A-9D31-4F62-B5C8-2D4E9A7F1034").get()

group = "com.carrerawifi.pc"
version = pcAppVersion

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(compose.ui)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation(kotlin("test-junit"))
}

compose.desktop {
    application {
        mainClass = "com.example.pc.MainKt"

        jvmArgs += listOf(
            "-Dfile.encoding=UTF-8",
            "-Dsun.java2d.dpiaware=true"
        )

        nativeDistributions {
            // Standalone distributable + native installer targets (Windows .exe/.msi built natively on Windows)
            targetFormats(TargetFormat.Exe, TargetFormat.Msi, TargetFormat.Deb)

            packageName = pcAppExecutableName
            packageVersion = pcAppVersion
            description = pcAppDescription
            vendor = pcAppPublisher
            copyright = pcAppCopyright

            // Explicit JDK 21 runtime modules bundled into the self-contained runtime image
            // so the end user never needs to install Java or Gradle.
            modules(
                "java.base",
                "java.desktop",
                "java.logging",
                "java.management",
                "java.naming",
                "java.prefs",
                "jdk.unsupported"
            )

            windows {
                iconFile.set(project.file("packaging/icons/carrera_wifi_pc.ico"))
                menu = true
                menuGroup = pcAppCommercialName
                shortcut = true
                dirChooser = true
                perUserInstall = false
                upgradeUuid = pcAppUpgradeUuid
                console = false
            }

            linux {
                iconFile.set(project.file("packaging/icons/carrera_wifi_pc.png"))
                menuGroup = "Game"
            }
        }
    }
}

tasks.test {
    useJUnit()
    testLogging {
        events("passed", "skipped", "failed")
    }
}

tasks.register("verifyPackagingMetadata") {
    group = "verification"
    description = "Valida recursos, iconos, metadatos y configuracion de empaquetado de Carrera WiFi PC."
    doLast {
        val ico = project.file("packaging/icons/carrera_wifi_pc.ico")
        val png = project.file("packaging/icons/carrera_wifi_pc.png")
        val iss = project.file("packaging/windows/CarreraWiFiPC.iss")
        val ps1 = project.file("packaging/windows/build-windows-installer.ps1")
        val readme = project.file("INSTALACION_WINDOWS.md")
        require(ico.exists() && ico.length() > 4096) { "Falta icono Windows .ico valido: ${ico.absolutePath}" }
        require(png.exists() && png.length() > 4096) { "Falta icono PNG 512px valido: ${png.absolutePath}" }
        require(iss.exists() && iss.length() > 1024) { "Falta script Inno Setup: ${iss.absolutePath}" }
        require(ps1.exists() && ps1.length() > 1024) { "Falta script PowerShell Windows: ${ps1.absolutePath}" }
        require(readme.exists() && readme.length() > 512) { "Falta guia de instalacion Windows: ${readme.absolutePath}" }
        println("Empaquetado verificado: $pcAppCommercialName v$pcAppVersion | Editor: $pcAppPublisher | Ejecutable: $pcAppExecutableName")
    }
}
