plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.wakelocks.fake"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(libs.sage.common.wakelocks)
            }
        }
        named("jvmSharedMain") {
            dependencies {
                implementation(libs.sage.common.di)
            }
        }
    }
}
