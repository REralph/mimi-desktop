package com.example.a2desktop.logic

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// The companion on the Vitality card as a MINI ANIMATED CHARACTER (2026-12-01). The pose library itself is not in the public repository (without it the card shows the emoji); each pose is saved as a short
// looping clip — the POSES — on a sprite sheet. A LOOK is a clip dressed for a feeling (colour drained, tinted blue or red, tipped over, with a bead of sweat, zzz, steam ...), and each SITUATION the card can be in
// (one of the six moods, asleep, a gym day, angry from bad habits, the score just went up or down) lists the looks it plays, one after the other. All of it is data (manifest.json beside the sheets), so a pose can be
// swapped or a feeling added without touching the code; this file is the plain Kotlin that reads it and works out which frame of which clip is on show at a moment. The drawing is in PoseAvatar.kt. The file is the
// same on the phone and the desktop apart from the package line; a test compares them.

/** How a clip repeats: round and round, forwards and then backwards (no jump at the end), or once through. */
enum class PoseLoop { LOOP, PINGPONG, ONCE }

/** One saved animation: [frames] pictures of [sheet] (left to right, top to bottom), [fps] a second; [still] is the picture that stands for it. */
@Serializable
data class PoseClip(
    val id: String,
    val label: String,
    val sheet: String,
    val frames: Int,
    val fps: Float = 10f,
    val still: Int = 0,
    val loop: PoseLoop = PoseLoop.LOOP,
    val from: String = "",
)

/**
 * One feeling: a clip with how it is dressed. [saturation] 1 is the colours as they are, 0 grey; [tint] (a "#RRGGBB") is mixed in by [tintAmount]; [brightness], [alpha]; [tilt] tips him over (84 lies him down);
 * [sway] rocks him side to side and [bob] up and down; [shiver] makes him tremble; [speed] plays the clip faster or slower; [overlays] are the little extras drawn with him (zzz, sweat, dizzy, hearts, steam).
 */
@Serializable
data class PoseLook(
    val id: String,
    val label: String,
    val clip: String,
    val saturation: Float = 1f,
    val tint: String = "#FFFFFF",
    val tintAmount: Float = 0f,
    val brightness: Float = 1f,
    val alpha: Float = 1f,
    val tilt: Float = 0f,
    val sway: Float = 0f,
    val bob: Float = 0f,
    val shiver: Boolean = false,
    val speed: Float = 1f,
    val overlays: List<String> = emptyList(),
)

/** The whole saved library: the size of one picture and the sheets' columns, the clips, the looks, and which looks each situation plays. */
@Serializable
data class PoseManifest(
    val frame: Int,
    val cols: Int,
    val clips: List<PoseClip>,
    val looks: List<PoseLook>,
    val situations: Map<String, List<String>>,
)

private val poseJson = Json { ignoreUnknownKeys = true }

/** The library as saved in manifest.json, or null when the text is not one. */
fun parsePoseManifest(text: String): PoseManifest? = runCatching { poseJson.decodeFromString<PoseManifest>(text) }.getOrNull()

fun PoseManifest.clip(id: String): PoseClip? = clips.firstOrNull { it.id == id }

fun PoseManifest.look(id: String): PoseLook? = looks.firstOrNull { it.id == id }

/** The looks a situation plays, in order (the ones whose clip is not saved are left out). */
fun PoseManifest.playlist(situation: String): List<PoseLook> = situations[situation].orEmpty().mapNotNull { look(it) }.filter { clip(it.clip) != null }

/** From this many bad habits (in the last week) he is angry whatever his mood. */
const val ANGRY_DAMAGE = 3

/** The situation the companion is in when nothing has just happened: asleep (nothing recorded yet), charged by the gym, angry about the bad habits, or the mood he is in. */
fun poseSituation(band: VitalityBand?, charged: Boolean, damage: Int): String = when {
    band == null -> "ASLEEP"
    charged -> "GYM"
    damage >= ANGRY_DAMAGE -> "ANGRY"
    else -> band.name
}

/** How dark the rain cloud over him is for [damage] bad habits: 0 none, up to 4 (a storm). */
fun cloudLevel(damage: Int): Int = damage.coerceIn(0, 4)

/** A "#RRGGBB" as 0xFFRRGGBB (white when it is not one). */
fun hexRgb(text: String): Int = runCatching { 0xFF000000.toInt() or text.removePrefix("#").toInt(16) }.getOrDefault(0xFFFFFFFF.toInt())

/** One picture on show: frame [index] of [clip], dressed as [look]. */
data class PoseFrame(val look: PoseLook, val clip: PoseClip, val index: Int)

/** What is on show at one moment: [now], and — while the next look is fading in over the last one — [before] with how far in [now] has got ([blend], 0 to 1). */
data class PoseShot(val now: PoseFrame, val before: PoseFrame? = null, val blend: Float = 1f)

/** How many steps of the clip one run of it takes: a LOOP or ONCE is all its pictures; a PINGPONG goes there and back (the end pictures only once). */
fun PoseClip.stepsPerRun(): Int = when (loop) {
    PoseLoop.PINGPONG -> max(2 * (frames - 1), 1)
    else -> max(frames, 1)
}

/** The picture of the clip on step [step] (counted from the start; 10 a second at the usual speed). */
fun PoseClip.indexAt(step: Long): Int {
    val n = max(frames, 1)
    return when (loop) {
        PoseLoop.LOOP -> (step % n).toInt()
        PoseLoop.ONCE -> min(max(step, 0L), n - 1L).toInt()
        PoseLoop.PINGPONG -> {
            val period = max(2 * (n - 1), 1)
            val k = (step % period).toInt()
            if (k < n) k else period - k
        }
    }
}

/** How long a look plays each time, per picture, in milliseconds. */
fun PoseLook.stepMs(clip: PoseClip): Float = 1000f / (clip.fps * speed).coerceAtLeast(0.5f)

/** Each look plays this many runs of its clip before the next one begins. */
const val POSE_RUNS_PER_LOOK = 2

/** How long the next look takes to fade in over the last one. */
const val POSE_FADE_MS = 240L

private fun PoseManifest.durationMs(look: PoseLook, clip: PoseClip): Long = max(1L, (clip.stepsPerRun() * POSE_RUNS_PER_LOOK * look.stepMs(clip)).toLong())

/** Still, the picture to show when nothing moves: the first look of the situation, at its still frame. Null when the situation has no looks saved. */
fun PoseManifest.stillShot(situation: String): PoseShot? {
    val look = playlist(situation).firstOrNull() ?: return null
    val clip = clip(look.clip) ?: return null
    return PoseShot(PoseFrame(look, clip, clip.still.coerceIn(0, max(clip.frames - 1, 0))))
}

/** What the situation shows [timeMs] milliseconds in: its looks one after the other, each for [POSE_RUNS_PER_LOOK] runs of its clip, round and round, with a short fade between them. Null when it has no looks. */
fun PoseManifest.shotAt(situation: String, timeMs: Long): PoseShot? {
    val parts = playlist(situation).map { it to clip(it.clip)!! }
    if (parts.isEmpty()) return null
    val durations = parts.map { (look, clip) -> durationMs(look, clip) }
    val cycle = durations.sum()
    var t = ((timeMs % cycle) + cycle) % cycle
    var i = 0
    while (t >= durations[i]) {
        t -= durations[i]
        i++
    }
    val (look, clip) = parts[i]
    val now = PoseFrame(look, clip, clip.indexAt((t / look.stepMs(clip)).toLong()))
    if (parts.size > 1 && t < POSE_FADE_MS) {
        val (pLook, pClip) = parts[(i - 1 + parts.size) % parts.size]
        val last = PoseFrame(pLook, pClip, pClip.indexAt((durations[(i - 1 + parts.size) % parts.size] / pLook.stepMs(pClip)).toLong() - 1))
        return PoseShot(now, last, t.toFloat() / POSE_FADE_MS)
    }
    return PoseShot(now)
}

/** An event's clip played through as [progress] goes from 0 to 1 (the jump when the score goes up, the "oops" when it goes down). Null when the situation has no looks. */
fun PoseManifest.progressShot(situation: String, progress: Float): PoseShot? {
    val look = playlist(situation).firstOrNull() ?: return null
    val clip = clip(look.clip) ?: return null
    val index = (progress.coerceIn(0f, 1f) * (clip.frames - 1)).roundToInt().coerceIn(0, max(clip.frames - 1, 0))
    return PoseShot(PoseFrame(look, clip, index))
}
