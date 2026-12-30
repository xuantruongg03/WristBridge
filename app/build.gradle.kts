import java.security.MessageDigest

plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Resolve once at build time. Installed APKs never fetch a watch face.
val mochi by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}
val watchFaceAssets = layout.buildDirectory.dir("generated/mochiAssets")
val prepareMochi by tasks.registering(Sync::class) {
    val expected = "5b7d31c1fe3c07491bfcab04b668f82cf71350808968758c84a23ac03952ccff"
    inputs.property("sha256", expected)
    from(mochi) {
        into("faces")
        eachFile {
            val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            check(digest.joinToString("") { "%02x".format(it) } == expected) {
                "Unexpected SHA-256 for ${file.name}"
            }
        }
    }
    into(watchFaceAssets)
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
        versionName = "1.1.6"
    }

    buildTypes {
        create("poc") {
            initWith(getByName("release"))
            isDebuggable = false
            // Signing happens after Gradle, only for verified main builds.
            signingConfig = null
        }
    }

    sourceSets["main"].assets.srcDir(watchFaceAssets)

    // Use the very same Zepp profiles checked against each released ZAB.
    sourceSets["main"].assets.srcDir("../cheetah/catalog")

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

tasks.named("preBuild") { dependsOn(prepareMochi) }

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    mochi("io.github.xuantruongg03:Mochi-S5:2.5@face")
    implementation("org.maplibre.gl:android-sdk:11.13.5")
    implementation("com.google.zxing:core:3.5.3")
    testImplementation("org.json:json:20240303")
    implementation(files("libs/xms-wearable-lib_1.4_release.aar"))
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
