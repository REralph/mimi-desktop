package com.example.a2desktop.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.loadImageBitmap

/** The saved poses of the companion (the mini animated character): the library in the jar's /poses folder — manifest.json and the sprite sheets (see logic/PosePack.kt, PoseAvatar.kt and tools/poses/README.md). */
internal object ResourcePoseSource : PoseSource {
    override fun manifest(): String? = runCatching { ResourcePoseSource::class.java.getResourceAsStream("/poses/manifest.json")?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()

    override fun sheet(name: String): ImageBitmap? = runCatching { ResourcePoseSource::class.java.getResourceAsStream("/poses/$name")?.use { loadImageBitmap(it) } }.getOrNull()
}
