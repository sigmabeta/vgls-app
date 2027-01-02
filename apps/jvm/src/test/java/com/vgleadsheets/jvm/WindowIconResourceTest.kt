package com.vgleadsheets.jvm

import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Test

class WindowIconResourceTest {
    @Test
    fun windowIconIsOnTheClasspathAndDecodes() {
        val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("icons/vgls-app.png")
            ?: error("icons/vgls-app.png is missing from the classpath")
        val image = stream.use { ImageIO.read(it) } ?: error("icons/vgls-app.png is not an image")
        assertEquals(256, image.width)
        assertEquals(256, image.height)
    }
}
