import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.time.LocalDate
import java.time.ZoneOffset

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

fun propOrEnv(name: String): String? =
  (findProperty(name) as String?)?.takeIf { it.isNotBlank() }
    ?: System.getenv(name)?.takeIf { it.isNotBlank() }

val appVersionName: String = (findProperty("appVersionName") as String?)?.takeIf { it.isNotBlank() } ?: "0.1.0"
val appVersionCode: Int = (findProperty("appVersionCode") as String?)?.toIntOrNull() ?: 1
val githubRepo: String = (findProperty("githubRepo") as String?)?.trim().orEmpty()
val buildDate: String = (findProperty("buildDate") as String?)?.takeIf { it.isNotBlank() }
  ?: LocalDate.now(ZoneOffset.UTC).toString()

val releaseKeystorePath = propOrEnv("KEYSTORE_PATH")
val releaseKeystorePassword = propOrEnv("KEYSTORE_PASSWORD")
val releaseKeyAlias = propOrEnv("KEY_ALIAS")
val releaseKeyPassword = propOrEnv("KEY_PASSWORD")
val hasReleaseSigning = !releaseKeystorePath.isNullOrBlank() &&
  file(releaseKeystorePath).exists() &&
  !releaseKeystorePassword.isNullOrBlank() &&
  !releaseKeyAlias.isNullOrBlank() &&
  !releaseKeyPassword.isNullOrBlank()

android {
  namespace = "com.samfoundsus.splitbuddy"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.samfoundsus.splitbuddy"
    minSdk = 24
    targetSdk = 37
    versionCode = appVersionCode
    versionName = appVersionName

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    buildConfigField("String", "GITHUB_REPO", "\"${githubRepo.replace("\"", "\\\"")}\"")
    buildConfigField("String", "BUILD_DATE", "\"${buildDate.replace("\"", "\\\"")}\"")

    ndk {
      abiFilters += listOf("arm64-v8a", "armeabi-v7a")
    }
  }

  androidResources {
    localeFilters += listOf("en")
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
    create("release") {
      if (hasReleaseSigning) {
        storeFile = file(releaseKeystorePath!!)
        storePassword = releaseKeystorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
      } else {
        val debugCfg = getByName("debugConfig")
        storeFile = debugCfg.storeFile
        storePassword = debugCfg.storePassword
        keyAlias = debugCfg.keyAlias
        keyPassword = debugCfg.keyPassword
      }
    }
  }

  buildTypes {
    release {
      isDebuggable = false
      isCrunchPngs = true
      isMinifyEnabled = true
      isShrinkResources = true
      vcsInfo {
        include = false
      }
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
  packaging {
    jniLibs {
      useLegacyPackaging = false
    }
    resources {
      excludes += listOf(
        "/META-INF/*.version",
        "/META-INF/*.properties",
        "/META-INF/AL2.0",
        "/META-INF/LGPL2.1",
        "/META-INF/com/android/build/gradle/app-metadata.properties",
        "/META-INF/androidx/annotation/annotation/LICENSE.txt",
        "/META-INF/androidx/collection/collection/LICENSE.txt",
        "/META-INF/androidx/collection/collection-ktx/LICENSE.txt",
        "/META-INF/androidx/lifecycle/lifecycle-common/LICENSE.txt",
        "/META-INF/androidx/lifecycle/lifecycle-common-java8/LICENSE.txt",
        "/DebugProbesKt.bin"
      )
    }
  }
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
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.text.google.fonts)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.zxing.core)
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
  "ksp"(libs.androidx.room.compiler)
}
