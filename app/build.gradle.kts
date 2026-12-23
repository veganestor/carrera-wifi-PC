import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.io.File

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.aistudio.carrerawifi.gmytnb"
    minSdk = 24
    targetSdk = 37
    versionCode = 2
    versionName = "1.1"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
  ignoreList.add("KEYSTORE_PATH")
  ignoreList.add("STORE_PASSWORD")
  ignoreList.add("KEY_PASSWORD")
  ignoreList.add("KEY_ALIAS")
}

// Fail-fast validation for Release signing: keeps Debug untouched, never invents credentials,
// and prevents accidental unsigned Release builds or reuse of debug.keystore.
val releaseKeystorePathProvider =
  providers.environmentVariable("KEYSTORE_PATH").orElse("${rootDir}/my-upload-key.jks")
val releaseStorePasswordPresent =
  providers.environmentVariable("STORE_PASSWORD").map { it.isNotBlank() }.orElse(false)
val releaseKeyPasswordPresent =
  providers.environmentVariable("KEY_PASSWORD").map { it.isNotBlank() }.orElse(false)
val debugKeystoreCanonicalPath = file("${rootDir}/debug.keystore").canonicalPath

val verifyReleaseSigningConfig =
  tasks.register("verifyReleaseSigningConfig") {
    group = "verification"
    description = "Valida la existencia del keystore y variables de entorno antes de firmar Release."
    val ksPath = releaseKeystorePathProvider
    val hasStorePass = releaseStorePasswordPresent
    val hasKeyPass = releaseKeyPasswordPresent
    val debugPath = debugKeystoreCanonicalPath

    doLast {
      val keystoreFile = File(ksPath.get())
      val missing = mutableListOf<String>()
      if (!keystoreFile.exists() || !keystoreFile.isFile || keystoreFile.length() == 0L) {
        missing +=
          "Keystore Release no encontrado en '${keystoreFile.path}' (define KEYSTORE_PATH o coloca my-upload-key.jks fuera del control de versiones)."
      } else if (keystoreFile.canonicalPath == debugPath) {
        throw GradleException(
          "Firma Release bloqueada: KEYSTORE_PATH apunta a debug.keystore. " +
            "Utiliza una clave privada propia e independiente para distribución Release."
        )
      }
      if (!hasStorePass.get()) {
        missing += "Variable de entorno STORE_PASSWORD ausente o vacía."
      }
      if (!hasKeyPass.get()) {
        missing += "Variable de entorno KEY_PASSWORD ausente o vacía."
      }
      if (missing.isNotEmpty()) {
        throw GradleException(
          "Compilación Release detenida por falta de credenciales seguras de firma:\n - " +
            missing.joinToString("\n - ") +
            "\nConsulta RELEASE_SIGNING_GUIDE.md para generar tu clave y configurar las variables de entorno sin guardar contraseñas en el repositorio."
        )
      }
    }
  }

tasks.matching {
  it.name == "packageRelease" || it.name == "signReleaseBundle" || it.name == "assembleRelease"
}.configureEach {
  dependsOn(verifyReleaseSigningConfig)
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
