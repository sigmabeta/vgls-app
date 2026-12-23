plugins {
    alias(libs.plugins.sage.kmp)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.telemetry.real"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(projects.vgls.common.telemetry.api)
            }
        }
        named("commonTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.sage.testing.testSupport)
            }
        }
    }
}
