plugins {
    alias(libs.plugins.sage.kmp)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.telemetry.api"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                // `TelemetryAction` is in public signatures, and features record through `Telemetry`.
                api(libs.sage.common.telemetry)
            }
        }
    }
}
