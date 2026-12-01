plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
}

fun env(nombre: String): String? = providers.environmentVariable(nombre).orNull?.takeIf { it.isNotBlank() }

android {
  namespace = "io.github.fleitasklisch.cursada"
  compileSdk { version = release(37) { minorApiLevel = 1 } }
  defaultConfig {
    applicationId = "io.github.fleitasklisch.cursada"
    minSdk = 26
    targetSdk = 37
    // En GitHub Actions llegan VERSION_CODE y VERSION_NAME; en local queda «1.0-dev».
    versionCode = env("VERSION_CODE")?.toIntOrNull() ?: 1
    versionName = env("VERSION_NAME") ?: "${providers.gradleProperty("cursada.version").get()}-dev"
  }

  // Firma de los releases: el keystore y sus claves llegan por variables de entorno (secretos de GitHub).
  val keystore = env("KEYSTORE_PATH")
  signingConfigs {
    if (keystore != null) create("release") {
      storeFile = file(keystore)
      storePassword = env("KEYSTORE_PASSWORD")
      keyAlias = env("KEY_ALIAS")
      keyPassword = env("KEY_PASSWORD")
    }
  }

  buildTypes {
    debug {
      // La versión de desarrollo convive con la publicada en el mismo teléfono.
      applicationIdSuffix = ".dev"
      manifestPlaceholders["appLabel"] = "Cursada dev"
    }
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      manifestPlaceholders["appLabel"] = "@string/app_name"
      if (keystore != null) signingConfig = signingConfigs.getByName("release")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = false
    shaders = false
  }

  // El plan de estudios (estático) vive en /backend y se empaqueta como asset
  sourceSets.getByName("main").assets.directories.add(rootProject.file("../backend").path)

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)

  // Datos personales (SQLite) + plan (JSON)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.room.ktx)
  ksp(libs.androidx.room.compiler)
  implementation(libs.kotlinx.serialization.json)

  // Widgets y tareas en segundo plano
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.androidx.glance.material3)
  implementation(libs.androidx.work.runtime.ktx)
}
