package com.example.a2desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import org.jetbrains.skia.EncodedImageFormat

/**
 * Draws [draw] onto a canvas of [background] (black unless said) of exactly [widthPx] x [heightPx] pixels (density 1, so 1 dp = 1 px) and returns the picture, so a
 * test can look at individual pixels of what the Life grid's block drawing really paints.
 */
@OptIn(ExperimentalComposeUiApi::class)
internal fun renderCanvas(widthPx: Int, heightPx: Int, background: Color = Color.Black, draw: DrawScope.() -> Unit): BufferedImage {
    val scene = ImageComposeScene(width = widthPx, height = heightPx, density = Density(1f)) {
        Canvas(Modifier.size(widthPx.dp, heightPx.dp).background(background)) { draw() }
    }
    try {
        scene.render(0)
        val png = scene.render(100_000_000).encodeToData(EncodedImageFormat.PNG)!!.bytes
        return javax.imageio.ImageIO.read(png.inputStream())
    } finally {
        scene.close()
    }
}

internal fun BufferedImage.r(x: Int, y: Int) = (getRGB(x, y) shr 16) and 0xFF
internal fun BufferedImage.g(x: Int, y: Int) = (getRGB(x, y) shr 8) and 0xFF
internal fun BufferedImage.b(x: Int, y: Int) = getRGB(x, y) and 0xFF
