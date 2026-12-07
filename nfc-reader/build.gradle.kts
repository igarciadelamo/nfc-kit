import kotlinx.validation.KotlinApiBuildTask
import kotlinx.validation.KotlinApiCompareTask
import org.gradle.api.publish.maven.MavenPublication

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.binary.compatibility.validator)
    alias(libs.plugins.dokka)
    // Ships with the Dokka plugin classpath; a second version would conflict.
    id("org.jetbrains.dokka-javadoc")
    `maven-publish`
}

kotlin {
    explicitApi()
}

android {
    namespace = "es.igarciadelamo.nfcreader"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

// AGP 9 compiles Kotlin itself, so the binary-compatibility-validator plugin
// registers no tasks: it only listens for the standalone kotlin-android plugin.
// Register BCV's own task types against the release compile output until AGP 9
// support lands upstream (Kotlin/binary-compatibility-validator#312).
afterEvaluate {
    val releaseKotlinClasses = tasks.named("compileReleaseKotlin").map { it.outputs.files }
    val releaseJavaClasses = tasks.named("compileReleaseJavaWithJavac").map { it.outputs.files }
    val apiBuild = tasks.register<KotlinApiBuildTask>("apiBuild") {
        inputClassesDirs.from(releaseKotlinClasses, releaseJavaClasses)
        outputApiFile.set(layout.buildDirectory.file("bcv/${project.name}.api"))
    }
    val apiCheckTask = tasks.register<KotlinApiCompareTask>("apiCheck") {
        group = "verification"
        description = "Checks the public API against api/${project.name}.api."
        projectApiFile.set(layout.projectDirectory.file("api/${project.name}.api"))
        generatedApiFile.set(apiBuild.flatMap { it.outputApiFile })
    }
    val apiDumpTask = tasks.register<Copy>("apiDump") {
        group = "verification"
        description = "Updates api/${project.name}.api from the release public API."
        from(apiBuild.flatMap { it.outputApiFile })
        into(layout.projectDirectory.dir("api"))
    }
    // apiDump writes the file apiCheck reads; order them when both are requested.
    apiCheckTask.configure { mustRunAfter(apiDumpTask) }
    tasks.named("check") {
        dependsOn(apiCheckTask)
    }
}

// The library only uses API 30 symbols (newer calls are guarded), so do not
// force consumers onto this project's compileSdk. AGP 9 would default the AAR
// metadata to compileSdk (37) otherwise.
androidComponents {
    onVariants { variant ->
        variant.aarMetadata.minCompileSdk {
            version = release(30)
        }
    }
}

val javadocJar = tasks.register<Jar>("javadocJar") {
    group = "documentation"
    description = "Assembles the Dokka Javadoc jar."
    dependsOn("dokkaGeneratePublicationJavadoc")
    from(layout.buildDirectory.dir("dokka/javadoc"))
    archiveClassifier.set("javadoc")
}

afterEvaluate {
    publishing {
        publications {
            create<MavenPublication>("release") {
                from(components["release"])
                artifact(javadocJar)
                groupId = project.group.toString()
                artifactId = project.name
                version = project.version.toString()

                pom {
                    name.set("nfc-reader")
                    description.set("Production NFC reader facade for nfc-kit.")
                    url.set("https://github.com/igarciadelamo/nfc-kit")
                    licenses {
                        license {
                            name.set("The Apache License, Version 2.0")
                            url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                        }
                    }
                    organization {
                        name.set("NFC Kit")
                        url.set("https://github.com/igarciadelamo/nfc-kit")
                    }
                    developers {
                        developer {
                            id.set("igarciadelamo")
                            name.set("Isidro Garcia del Amo")
                            email.set("isidro.garcia@gmail.com")
                        }
                    }
                    issueManagement {
                        system.set("GitHub")
                        url.set("https://github.com/igarciadelamo/nfc-kit/issues")
                    }
                    scm {
                        connection.set("scm:git:git@github.com:igarciadelamo/nfc-kit.git")
                        developerConnection.set("scm:git:git@github.com:igarciadelamo/nfc-kit.git")
                        url.set("https://github.com/igarciadelamo/nfc-kit")
                    }
                }
            }
        }
    }
}

dependencies {
    testImplementation(libs.junit)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
