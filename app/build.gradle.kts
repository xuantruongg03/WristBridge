plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.xuantruongg03.wristbridge"
    compileSdk = 36
    packaging.resources.excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"

    defaultConfig {
        applicationId = "io.github.xuantruongg03.wristbridge"
        minSdk = 26
        targetSdk = 36
        // The existing Android workflow has a monotonic run number. Reruns keep their code.
        versionCode = providers.gradleProperty("ciBuildNumber").orNull?.let {
            5 + it.toInt().also { number -> require(number in 1..2_099_999_995) }
        } ?: 5
        versionName = "0.4.2"
        // Public HTTPS host only. Xiaomi application credentials belong on the server.
        val loginHost = providers.gradleProperty("xiaomiLoginHost").orNull.orEmpty()
        val dnsName = Regex("""(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}""")
        require(loginHost.isEmpty() || (loginHost.length <= 253 && dnsName.matches(loginHost))) {
            "xiaomiLoginHost must be a DNS host, without scheme, path or credentials"
        }
        buildConfigField("String", "XIAOMI_LOGIN_HOST", "\"$loginHost\"")
    }

    buildTypes {
        create("poc") {
            initWith(getByName("release"))
            isDebuggable = false
            // Signing happens after Gradle, only for verified main builds.
            signingConfig = null
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":protocol:xiaomi"))
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
