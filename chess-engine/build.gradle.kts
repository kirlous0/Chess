plugins {
  alias(libs.plugins.android.library)
}

val sdkRoot = System.getenv("ANDROID_SDK_ROOT") ?: System.getenv("ANDROID_HOME")
val hasNdkAndCmake = sdkRoot != null &&
  file("$sdkRoot/ndk").let { it.exists() && (it.listFiles()?.isNotEmpty() == true) } &&
  file("$sdkRoot/cmake").let { it.exists() && (it.listFiles()?.isNotEmpty() == true) }

android {
  namespace = "com.example.chess.engine"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    minSdk = 24
    consumerProguardFiles("consumer-rules.pro")
    buildConfigField("boolean", "HAS_NATIVE_NDK", hasNdkAndCmake.toString())

    if (hasNdkAndCmake) {
      externalNativeBuild {
        cmake {
          cppFlags("-std=c++17 -O3 -fno-exceptions")
          arguments("-DANDROID_STL=c++_shared")
        }
      }
    }
  }

  buildFeatures {
    buildConfig = true
  }

  if (hasNdkAndCmake) {
    externalNativeBuild {
      cmake {
        path = file("src/main/cpp/CMakeLists.txt")
      }
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
}

dependencies {
  implementation(project(":chess-core"))
  implementation(libs.androidx.core.ktx)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.coroutines.android)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}
