plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.sage.compose.kmp)
    // VglsStringId is @Serializable (persisted inside NotifState via kotlinx.serialization).
    alias(libs.plugins.kotlin.serialization)
    // Compose resources convention for the string-resource codegen (Res.allStringResources). This
    // is the SINGLE source of string values (src/commonMain/composeResources/values/strings.xml)
    // for every platform — replacing the old Android R.string + AndroidStringProvider path.
    alias(libs.plugins.sage.compose.resources)
    // Only for `compose.desktop.currentOs`: jvmTest loads the real string table and Compose's
    // getString asks Skiko for the system theme.
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.common.strings"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(libs.sage.common.ui.strings)
                implementation(libs.sage.common.ui.stringResources)
                implementation(libs.jetbrains.compose.resources)
                implementation(libs.kotlinx.serialization.core)
                api(libs.sage.common.connectivity)
            }
        }
        named("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.sage.testing.testSupport)
                implementation(compose.desktop.currentOs)
            }
        }
    }
}

sageComposeResources {
    resourcePackage("com.vgleadsheets.strings.generated.resources")
}
