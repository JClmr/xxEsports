import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// 三个开关都在 gradle.properties：默认演示模式（不连服务器也能跑全套），接真后端就改那儿，别改这儿。
val demoMode = providers.gradleProperty("xx.demoMode").orElse("true").get().toBoolean()
val apiBaseUrl = providers.gradleProperty("xx.apiBaseUrl").orElse("http://10.0.2.2:8080").get()
val wsBaseUrl = providers.gradleProperty("xx.wsBaseUrl").orElse("ws://10.0.2.2:8080/ws").get()

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "jclm.sjz.xx.merchant"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    defaultConfig {
        applicationId = "jclm.sjz.xx.merchant"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }
    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
            buildConfigField("String", "WS_BASE_URL", "\"$wsBaseUrl\"")
            buildConfigField("boolean", "DEMO_MODE", demoMode.toString())
        }
        release {
            isMinifyEnabled = false
            buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
            buildConfigField("String", "WS_BASE_URL", "\"$wsBaseUrl\"")
            buildConfigField("boolean", "DEMO_MODE", demoMode.toString())
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core"))
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
