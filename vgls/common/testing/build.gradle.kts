plugins {
    alias(libs.plugins.sage.jvm)
}

// Test doubles shared by the unit tests of several modules. Add it to test source sets only.

dependencies {
    // OpenFilesFileSystem is an okio FileSystem.
    api(libs.okio)
}
