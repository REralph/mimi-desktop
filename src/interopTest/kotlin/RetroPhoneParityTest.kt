package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.skia.Bitmap

/**
 * The retro jelly phone is one file carried by both apps (2026-11-27). This fails if the phone's copy and the desktop's ever differ in anything but the package line — and draws both, connected and not, to check
 * the two pictures are identical pixel for pixel.
 */
class RetroPhoneParityTest {
    private fun code(path: String) = File(path).readLines().filter { it.isNotBlank() && !it.trimStart().startsWith("//") && !it.startsWith("package ") }

    @Test fun thePhoneAndTheDesktopCarryTheSameFile() {
        assertEquals(
            code("build/phone-link/com/example/a2/ui/theme/RetroPhone.kt"),
            code("src/main/kotlin/com/example/a2desktop/ui/RetroPhone.kt"),
            "RetroPhone.kt has drifted between the phone and desktop projects",
        )
    }

    private fun picture(phone: Boolean, connected: Boolean): Bitmap {
        val scene = ImageComposeScene(width = 88, height = 88, density = Density(1f)) {
            Box(Modifier.size(88.dp).background(Color(0xFF18191C))) {
                if (phone) com.example.a2.ui.theme.RetroPhone(connected = connected, size = 88.dp) else com.example.a2desktop.ui.RetroPhone(connected = connected, size = 88.dp)
            }
        }
        try {
            return Bitmap.makeFromImage(scene.render(0))
        } finally {
            scene.close()
        }
    }

    @Test fun thePhonesCopyDrawsTheSamePictureAsTheDesktopsConnectedAndNot() {
        for (connected in listOf(true, false)) {
            val phone = picture(phone = true, connected = connected)
            val desktop = picture(phone = false, connected = connected)
            for (y in 0 until 88) for (x in 0 until 88) assertEquals(desktop.getColor(x, y), phone.getColor(x, y), "pixel $x,$y (connected = $connected)")
        }
    }
}
