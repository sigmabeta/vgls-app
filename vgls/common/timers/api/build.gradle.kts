plugins {
    alias(libs.plugins.sage.kmp)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.timers"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                implementation(libs.jetbrains.compose.runtime)
            }
        }
        named("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
            }
        }
    }
}
