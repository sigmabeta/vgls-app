plugins {
    alias(libs.plugins.sage.android)
}

android {
    namespace = "com.vgleadsheets.icons"
}

dependencies {
    implementation(projects.vgls.common.ui.theme.api)
}
