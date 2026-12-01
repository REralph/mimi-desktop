package com.example.a2desktop.kindle

import com.example.a2desktop.data.Place
import java.io.File
import java.security.SecureRandom
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * The Kindle page's settings, kept on this PC only (`%APPDATA%\a2-desktop\kindle.json`, never in the repo):
 * the port, the secret [key] that is part of the page's address (so nobody else on the Wi-Fi can tick things),
 * and the town for its weather ([place]; when missing, the town chosen on the Skin care page is used).
 * [buses] are the live bus times shown at the top (stop + route; empty = no bus section). [enabled] false turns the page off.
 */
@Serializable
data class KindleSettings(
    val enabled: Boolean = true,
    val port: Int = DEFAULT_PORT,
    val key: String = "",
    val place: Place? = null,
    val buses: List<BusWatch> = emptyList(),
) {
    companion object {
        const val DEFAULT_PORT = 8737
        private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

        /** Reads [file]; a missing or damaged file (or one without a key) gets a fresh key and is written back. */
        fun load(file: File): KindleSettings {
            val read = runCatching { json.decodeFromString<KindleSettings>(file.readText()) }.getOrNull()
            if (read != null && read.key.length >= 6) return read
            val made = (read ?: KindleSettings()).copy(key = newKey())
            runCatching {
                file.parentFile?.mkdirs()
                file.writeText(json.encodeToString(made))
            }
            return made
        }

        fun default(): File =
            File(File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "a2-desktop"), "kindle.json")

        /** 8 letters and digits that can't be mixed up when typed on a Kindle keyboard (no 0/o, 1/l/i). */
        fun newKey(random: SecureRandom = SecureRandom()): String {
            val chars = "abcdefghjkmnpqrstuvwxyz23456789"
            return (1..8).map { chars[random.nextInt(chars.length)] }.joinToString("")
        }
    }
}
