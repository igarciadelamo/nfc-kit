import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.dsl.ManagedVirtualDevice
import com.android.build.api.dsl.TestExtension
import com.android.build.api.dsl.TestOptions

plugins {
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.dokka)
    alias(libs.plugins.spotless)
}

// Aggregate the two published libraries into one API reference. The docs
// workflow deploys build/dokka/html to GitHub Pages.
dependencies {
    dokka(project(":nfc-reader"))
    dokka(project(":nfc-test"))
}

// Single source of truth for Gradle Managed Devices.
//
// Applied by convention to every Android module, so the device set and the
// allDevicesGroupAndroidTest alias never get copied between build files.
subprojects {
    fun configureManagedDevices(testOptions: TestOptions) {
        testOptions.animationsDisabled = true

        fun device(name: String, sdk: Int): ManagedVirtualDevice =
            testOptions.managedDevices.localDevices.create(name) {
                device = "Pixel 6"
                apiLevel = sdk
                systemImageSource = "aosp"
            }

        val api26 = device("api26", 26)
        val api30 = device("api30", 30)
        val api34 = device("api34", 34)
        val api35 = device("api35", 35)
        val api36 = device("api36", 36)
        val api37 = device("api37", 37)

        testOptions.managedDevices.groups.create("allDevices").targetDevices
            .addAll(listOf(api30, api34, api35, api36, api37))

        // Compatibility floor, kept separate so the main matrix stays at 30+.
        testOptions.managedDevices.groups.create("compat").targetDevices
            .add(api26)

        // AGP generates allDevicesGroupDebugAndroidTest; keep the documented
        // entry point stable in every module.
        tasks.register("allDevicesGroupAndroidTest") {
            group = "verification"
            description = "Alias for allDevicesGroupDebugAndroidTest."
            dependsOn("allDevicesGroupDebugAndroidTest")
        }

        tasks.register("compatGroupAndroidTest") {
            group = "verification"
            description = "Alias for compatGroupDebugAndroidTest."
            dependsOn("compatGroupDebugAndroidTest")
        }
    }

    pluginManager.withPlugin("com.android.application") {
        configureManagedDevices(extensions.getByType(ApplicationExtension::class.java).testOptions)
    }
    pluginManager.withPlugin("com.android.library") {
        configureManagedDevices(extensions.getByType(LibraryExtension::class.java).testOptions)
    }
    pluginManager.withPlugin("com.android.test") {
        configureManagedDevices(extensions.getByType(TestExtension::class.java).testOptions)
    }
}

// Formatting is applied from the root project so one command covers every
// module. `spotlessCheck` runs in CI and fails on any unformatted Kotlin file.
spotless {
    kotlin {
        target("**/*.kt")
        targetExclude("**/build/**", ".gradle/**")
        ktlint(libs.versions.ktlint.get())
    }

    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**", ".gradle/**")
        ktlint(libs.versions.ktlint.get())
    }

    format("xml") {
        target("**/*.xml")
        targetExclude("**/build/**", ".gradle/**")
        trimTrailingWhitespace()
        endWithNewline()
    }
}
