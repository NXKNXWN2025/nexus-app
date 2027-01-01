import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.secrets)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.nexus.studios"
    minSdk = 26
    targetSdk = 36
    versionCode = 13
    versionName = "2.0.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    buildConfigField("String", "SUPABASE_URL", "\"\"")
    buildConfigField("String", "SUPABASE_ANON_KEY", "\"\"")
    buildConfigField("String", "GEMINI_API_KEY", "\"\"")
    buildConfigField("String", "BINANCE_API_KEY", "\"\"")
    buildConfigField("String", "BINANCE_SECRET_KEY", "\"\"")
    buildConfigField("String", "BINANCE_PUBLIC_KEY", "\"\"")
    buildConfigField("String", "CARTESIA_API_KEY", "\"${System.getenv("CARTESIA_API_KEY") ?: ""}\"")
  }

  val localSigningProps = Properties().apply {
    val propsFile = file("${rootDir}/.private_keys/signing.properties")
    if (propsFile.exists()) {
      propsFile.inputStream().use { load(it) }
    }
  }
  val resolvedStorePath = System.getenv("KEYSTORE_PATH")
    ?: localSigningProps.getProperty("storeFile")?.let { "${rootDir}/$it" }
    ?: "${rootDir}/nexus-release.jks"
  val resolvedStorePassword = System.getenv("STORE_PASSWORD")
    ?: localSigningProps.getProperty("storePassword")
  val resolvedKeyAlias = System.getenv("KEY_ALIAS")
    ?: localSigningProps.getProperty("keyAlias")
    ?: "upload"
  val resolvedKeyPassword = System.getenv("KEY_PASSWORD")
    ?: localSigningProps.getProperty("keyPassword")

  signingConfigs {
    create("release") {
      val preferred = file(resolvedStorePath)
      val fallback = file("${rootDir}/my-upload-key.jks")
      storeFile = if (preferred.exists() || !System.getenv("KEYSTORE_PATH").isNullOrBlank()) preferred else fallback
      storePassword = resolvedStorePassword
      keyAlias = resolvedKeyAlias
      keyPassword = resolvedKeyPassword
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    val hasReleaseSigning = (file(resolvedStorePath).exists() ||
      file("${rootDir}/my-upload-key.jks").exists()) &&
      !resolvedStorePassword.isNullOrBlank() &&
      !resolvedKeyPassword.isNullOrBlank()
    val customDebugKeystore = file("${rootDir}/debug.keystore")

    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      ndk {
        abiFilters += listOf("arm64-v8a", "armeabi-v7a")
      }
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = when {
        hasReleaseSigning -> signingConfigs.getByName("release")
        customDebugKeystore.exists() -> signingConfigs.getByName("debugConfig")
        else -> signingConfigs.getByName("debug")
      }
    }
    debug {
      signingConfig = when {
        hasReleaseSigning -> signingConfigs.getByName("release")
        customDebugKeystore.exists() -> signingConfigs.getByName("debugConfig")
        else -> signingConfigs.getByName("debug")
      }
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
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  // ---- Tecnologías de UI ----
  implementation("com.airbnb.android:lottie-compose:6.4.0")
  implementation("com.google.mlkit:face-detection:16.1.6")
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.documentfile)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation("net.zetetic:android-database-sqlcipher:4.5.4")
  implementation("androidx.sqlite:sqlite:2.4.0")
  implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.play.services.location)
  implementation("androidx.appcompat:appcompat:1.6.1")
  implementation("androidx.fragment:fragment-ktx:1.6.2")
  implementation(libs.retrofit)
  implementation(libs.converter.gson)
  implementation(libs.stripe.android)
  implementation("androidx.biometric:biometric:1.2.0-alpha05")
  implementation("androidx.security:security-crypto:1.1.0-alpha06")
  implementation("com.google.zxing:core:3.5.3")
  implementation("androidx.health.connect:connect-client:1.1.0-alpha11")
  implementation("com.google.android.play:integrity:1.4.0")
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.vico.compose)
  implementation(libs.vico.compose.m3)
  implementation(libs.vico.core)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}

val buildDirFile = layout.buildDirectory.asFile.get()
val projectDirFile = projectDir

tasks.register("copyApkToAppFolder") {
    val buildDir = layout.buildDirectory.asFile.get()
    val projectDir = layout.projectDirectory.asFile
    val src = File(buildDir, "outputs/apk/debug/app-debug.apk")
    val dst = File(projectDir, "nexus.3.1.0.apk")
    
    inputs.file(src)
    outputs.file(dst)
    
    doFirst {
        dst.parentFile?.listFiles()?.forEach { file ->
            if (file.name.startsWith("nexus.") && file.name.endsWith(".apk") && file.name != dst.name) {
                file.delete()
            }
        }
    }
    
    doLast {
        if (src.exists()) {
            src.copyTo(dst, overwrite = true)
            println("APK copied successfully to: ${dst.absolutePath}")
        } else {
            println("Source APK not found at: ${src.absolutePath}")
        }
    }
}

afterEvaluate {
    tasks.findByName("assembleDebug")?.finalizedBy("copyApkToAppFolder")
}


