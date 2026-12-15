package com.vgleadsheets.buildinfo

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.w3c.dom.Element

class RemasteredActivityManifestTest {
    @Test
    fun `RemasteredActivity handles all known configuration changes in place`() {
        val manifest = manifestFile()
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val document = factory.newDocumentBuilder().parse(manifest)
        val activities = document.getElementsByTagName("activity")
        val activity = (0 until activities.length)
            .map { activities.item(it) as Element }
            .firstOrNull { it.getAttributeNS(ANDROID_NAMESPACE, "name") == REMASTERED_ACTIVITY }

        assertNotNull("RemasteredActivity <activity> not found in $manifest", activity)
        assertEquals(
            "allKnown",
            activity!!.getAttributeNS(ANDROID_NAMESPACE, "configChanges"),
        )
    }

    private fun manifestFile(): File {
        var directory: File? = File("").absoluteFile
        while (directory != null) {
            if (File(directory, "settings.gradle.kts").isFile) {
                return File(directory, MANIFEST_PATH).also {
                    check(it.isFile) { "Manifest not found at $it" }
                }
            }
            directory = directory.parentFile
        }
        error("Could not find repository root from ${File("").absolutePath}")
    }

    private companion object {
        const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
        const val REMASTERED_ACTIVITY = "com.vgleadsheets.remaster.RemasteredActivity"
        const val MANIFEST_PATH = "vgls/android/activity/real/src/main/AndroidManifest.xml"
    }
}
