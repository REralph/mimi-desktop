package com.example.a2desktop

import com.example.a2.ui.theme.makeStars as phoneMakeStars
import com.example.a2.ui.theme.starAlpha as phoneStarAlpha
import com.example.a2.ui.theme.starX as phoneStarX
import com.example.a2.ui.theme.starY as phoneStarY
import com.example.a2.ui.theme.starsFor as phoneStarsFor
import com.example.a2desktop.ui.makeStars
import com.example.a2desktop.ui.starAlpha
import com.example.a2desktop.ui.starX
import com.example.a2desktop.ui.starY
import com.example.a2desktop.ui.starsFor
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The slow starry-snow background is one file carried by both apps. This fails if the phone's copy and the desktop's ever differ in anything but the
 * package line — and checks, on the phone's own compiled copy, that it makes the same stars and moves them the same way.
 */
class StarfieldParityTest {
    private fun code(path: String) = File(path).readLines().filter { it.isNotBlank() && !it.trimStart().startsWith("//") && !it.startsWith("package ") }

    @Test fun thePhoneAndTheDesktopCarryTheSameFile() {
        assertEquals(
            code("build/phone-link/com/example/a2/ui/theme/StarfieldBackground.kt"),
            code("src/main/kotlin/com/example/a2desktop/ui/StarfieldBackground.kt"),
            "StarfieldBackground.kt has drifted between the phone and desktop projects",
        )
    }

    @Test fun thePhonesCopyMakesTheSameStarsAndMovesThemTheSameWay() {
        val phone = phoneMakeStars()
        val desktop = makeStars()
        assertEquals(desktop.size, phone.size)
        desktop.zip(phone).forEach { (d, p) ->
            listOf(0f, 3.5f, 60f, 4000f).forEach { t ->
                assertEquals(starX(d, t), phoneStarX(p, t), 0f)
                assertEquals(starY(d, t), phoneStarY(p, t), 0f)
                assertEquals(starAlpha(d, t), phoneStarAlpha(p, t), 0f)
            }
        }
        assertEquals(starsFor(360f, 800f), phoneStarsFor(360f, 800f))
        assertEquals(starsFor(1360f, 860f), phoneStarsFor(1360f, 860f))
    }
}
