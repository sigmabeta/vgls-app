package com.vgleadsheets.buildinfo

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element

class RemasteredActivityManifestTest {
    @Test
    fun `RemasteredActivity handles all known configuration changes in place`() {
        val manifest = manifestFile(ACTIVITY_MANIFEST_PATH)
        val activities = manifest.getElementsByTagName("activity")
        val activity = (0 until activities.length)
            .map { activities.item(it) as Element }
            .firstOrNull { it.getAttributeNS(ANDROID_NAMESPACE, "name") == REMASTERED_ACTIVITY }

        assertNotNull("RemasteredActivity <activity> not found in $manifest", activity)
        assertEquals(
            "allKnown",
            activity!!.getAttributeNS(ANDROID_NAMESPACE, "configChanges"),
        )
        assertEquals(
            "",
            activity.getAttributeNS(ANDROID_NAMESPACE, "theme"),
        )
    }

    @Test
    fun `the app launches in SAGE's shared launch theme`() {
        val manifest = manifestFile(APP_MANIFEST_PATH)
        val application = manifest.getElementsByTagName("application").item(0) as Element
        assertEquals(
            "@style/Theme.Sage.Starting",
            application.getAttributeNS(ANDROID_NAMESPACE, "theme"),
        )
    }

    private fun manifestFile(path: String): Document {
        var directory: File? = File("").absoluteFile
        while (directory != null) {
            if (File(directory, "settings.gradle.kts").isFile) {
                val manifest = File(directory, path).also {
                    check(it.isFile) { "Manifest not found at $it" }
                }
                return DocumentBuilderFactory.newInstance()
                    .apply { isNamespaceAware = true }
                    .newDocumentBuilder()
                    .parse(manifest)
            }
            directory = directory.parentFile
        }
        error("Could not find repository root from ${File("").absolutePath}")
    }

    private companion object {
        const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
        const val REMASTERED_ACTIVITY = "com.vgleadsheets.remaster.RemasteredActivity"
        const val ACTIVITY_MANIFEST_PATH = "vgls/android/activity/real/src/main/AndroidManifest.xml"
        const val APP_MANIFEST_PATH = "apps/android/src/main/AndroidManifest.xml"
    }
}
