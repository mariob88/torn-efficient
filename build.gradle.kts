buildscript {
    configurations.classpath {
        resolutionStrategy {
            // SEC-04: the AGP/KSP plugin classpath (Gradle build-time only,
            // never shipped in the APK) pulls transitive artifacts with open
            // Dependabot alerts. Keep these in sync with the override block in
            // app/build.gradle.kts.
            force(
                "org.bouncycastle:bcprov-jdk18on:1.87",
                "org.bouncycastle:bcpkix-jdk18on:1.87",
                "org.bouncycastle:bcutil-jdk18on:1.87",
                "com.google.guava:guava:33.8.0-jre",
                "org.apache.commons:commons-lang3:3.22.0",
                "org.apache.httpcomponents:httpclient:4.5.14",
                "org.bitbucket.b_c:jose4j:0.9.7",
                "org.jdom:jdom2:2.0.6.1",
            )
        }
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
}