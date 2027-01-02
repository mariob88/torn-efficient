import java.util.Properties

plugins {
    // AGP 9.0+ has built-in Kotlin: the org.jetbrains.kotlin.android plugin is
    // no longer applied (it fails if it is). KGP/KSP versions are aligned by
    // Gradle from the kotlin-serialization and compose-compiler plugins below.
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

// Room schema export (SEC-17): write schema JSON to app/schemas/
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// SEC-05: release signing credentials are never committed. They come from the
// environment (CI) or from keystore.properties at the repository root (local
// builds). When neither is present the release build stays unsigned, which is
// useful for inspection but must not be distributed; the Release workflow
// refuses to ship an unsigned or debug-signed APK. See docs/release-signing.md.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun signingSetting(envName: String, propertyName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingSetting("TORN_RELEASE_STORE_FILE", "storeFile")
val releaseStorePassword = signingSetting("TORN_RELEASE_STORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingSetting("TORN_RELEASE_KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingSetting("TORN_RELEASE_KEY_PASSWORD", "keyPassword")
val releaseSigningValues = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword
)
val configuredSigningValues = releaseSigningValues.count { it != null }
check(configuredSigningValues == 0 || configuredSigningValues == releaseSigningValues.size) {
    "Release signing is partially configured. Set all of TORN_RELEASE_STORE_FILE, " +
        "TORN_RELEASE_STORE_PASSWORD, TORN_RELEASE_KEY_ALIAS and " +
        "TORN_RELEASE_KEY_PASSWORD (or the matching keystore.properties keys), or none."
}
val hasReleaseSigning = configuredSigningValues == releaseSigningValues.size

// Parallel-agent device testing (AGENTS.md §3): building with -PagentId=<slug>
// (or the AGENT_ID environment variable) gives the DEBUG build its own
// applicationId, com.torn.efficient.<slug>, so several agents can install and
// test different builds side by side on the one Waydroid instance without
// overwriting each other. The namespace, code, and the release applicationId
// are unchanged; the suffix applies to debug builds only.
val agentIdRaw = ((findProperty("agentId") as String?)?.trim()?.takeIf { it.isNotEmpty() }
    ?: System.getenv("AGENT_ID")?.trim()?.takeIf { it.isNotEmpty() })
val agentIdSlug = agentIdRaw
    ?.lowercase()
    ?.map { c -> if (c.isLetterOrDigit() || c == '_') c else '_' }
    ?.joinToString("")
    ?.takeIf { it.isNotEmpty() }
    ?.let { if (it.first().isDigit()) "a$it" else it }

android {
    namespace = "com.torn.efficient"
    // compileSdk tracks the newest SDK required by the dependency graph
    // (Compose BOM 2026.12.00, okhttp 5.x via ktor) declares AAR metadata
    // requiring SDK 37.1+. targetSdk tracks the latest stable API level (37);
    // bumped from 35 to clear the OldTargetApi lint alert. Decision recorded
    // in the PR description (AGENTS.md §4).
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.torn.efficient"
        minSdk = 24
        targetSdk = 37
        versionCode = 10
        versionName = "0.7.0"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                // Relative paths are resolved against the repository root.
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // See agentIdSlug above: each parallel agent gets its own package
            // (com.torn.efficient.<slug>) so installs never clobber each other
            // on the shared Waydroid instance.
            if (agentIdSlug != null) {
                applicationIdSuffix = ".$agentIdSlug"
                logger.lifecycle("torn-efficient: agent build — debug applicationId is com.torn.efficient.$agentIdSlug")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Null when no release credentials are configured: the build still
            // produces an unsigned APK instead of silently using the debug key.
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        // JVM unit tests run without the Android framework: android.util.Log
        // (and friends) must return defaults instead of throwing, because
        // ChainWatcher logs inside its poll-loop catch blocks.
        unitTests {
            isReturnDefaultValues = true
        }
    }

    // Force JDK 17 for the Kotlin compiler (system default may be newer).
    // With built-in Kotlin, jvmTarget defaults to compileOptions.targetCompatibility.
    kotlin {
        jvmToolchain(17)
    }

    buildFeatures {
        compose = true
        // SEC-07: the shared HTTP client sends "torn-efficient/<versionName>".
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

configurations.configureEach {
    resolutionStrategy {
        // SEC-04: the Android lint / KSP tooling classpaths pull transitive
        // artifacts with open Dependabot alerts. All of these are build-time
        // only and never shipped in the APK. Keep these in sync with the
        // buildscript override block in build.gradle.kts.
        force(
            // AGP lint tooling: GHSA-9pwp-9qqc-pr26 (critical), patched in
            // 1.85; also covers the other Bouncy Castle 1.85+ advisories.
            "org.bouncycastle:bcprov-jdk18on:1.87",
            "org.bouncycastle:bcpkix-jdk18on:1.87",
            "org.bouncycastle:bcutil-jdk18on:1.87",
            // GHSA-xxph-c9ww-hj94 (high), patched in 33.7.2.
            "com.google.guava:guava:33.8.0-jre",
            // GHSA-j288-q9x7-2f5v (medium), patched in 3.18.0.
            "org.apache.commons:commons-lang3:3.22.0",
            // GHSA-7r82-7xv7-xcpj (medium), patched in 4.5.13.
            "org.apache.httpcomponents:httpclient:4.5.14",
            // GHSA-3677-xxcr-wjqv (high), patched in 0.9.6.
            "org.bitbucket.b_c:jose4j:0.9.7",
            // GHSA-2363-cqg2-863c (high), patched in 2.0.6.1.
            "org.jdom:jdom2:2.0.6.1",
        )
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // Coil: avatar rendering. Justified in the PR — WebP negotiation
    // (122 KB PNG -> 20 KB), size()-targeted downsampling (no thumbnail
    // endpoint exists), and reuse of the OkHttp stack already shipped.
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.network.cache.control)
    // Stock-market logos from Torn are SVG; coil-svg decodes them in the same
    // Coil pipeline. Justified in the PR (real brand assets, no custom parser).
    implementation(libs.coil.svg)
    // SEC-03: explicit OkHttp pin for the Coil image fetcher timeouts below;
    // certificate pinning stays deferred until CVE-2026-129482 is fixed
    // (tracked in https://github.com/mariob88/torn-efficient/issues/135).
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.androidx.room.testing)

    // SEC-04: security-crypto 1.1.0 still declares tink-android 1.8.0 at
    // runtime. Force the latest Tink so the AEAD/MAC primitives come from a
    // maintained release (CVE-2026-15432, unreachable via the AEAD paths used
    // here but flagged by SCA).
    constraints {
        implementation(libs.tink.android)
    }
}

// SEC-04: lock the full dependency graph so the dependency-review-action
// SCA gate has real data to review on pull requests.
dependencyLocking {
    lockAllConfigurations()
}