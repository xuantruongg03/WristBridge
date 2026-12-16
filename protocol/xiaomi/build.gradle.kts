plugins { kotlin("jvm") }

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation("com.google.protobuf:protobuf-java:3.25.5")
    implementation("org.bouncycastle:bcprov-jdk18on:1.81")
    implementation("com.google.code.gson:gson:2.11.0") { isTransitive = false }
    testImplementation("junit:junit:4.13.2")
}
