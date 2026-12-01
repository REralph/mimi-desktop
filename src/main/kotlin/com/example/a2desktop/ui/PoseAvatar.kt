package com.example.a2desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.a2desktop.logic.ANGRY_DAMAGE
import com.example.a2desktop.logic.PoseClip
import com.example.a2desktop.logic.PoseFrame
import com.example.a2desktop.logic.PoseLook
import com.example.a2desktop.logic.PoseManifest
import com.example.a2desktop.logic.PoseShot
import com.example.a2desktop.logic.VitalityBand
import com.example.a2desktop.logic.clip
import com.example.a2desktop.logic.cloudLevel
import com.example.a2desktop.logic.hexRgb
import com.example.a2desktop.logic.parsePoseManifest
import com.example.a2desktop.logic.playlist
import com.example.a2desktop.logic.poseSituation
import com.example.a2desktop.logic.progressShot
import com.example.a2desktop.logic.shotAt
import com.example.a2desktop.logic.stillShot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The companion drawn as the mini animated character (2026-12-01): the current frame of the clip of the look the situation plays (see PosePack.kt), dressed by the look (colours drained or tinted, tipped over,
// rocking, trembling), with the little extras (zzz, a bead of sweat, dizzy stars, hearts, steam) and — for bad habits — a rain cloud over him that gets darker the more there are. Plain Compose with no Android
// classes, so the desktop project can draw the phone's copy in its tests. The file is the same on the phone and the desktop apart from the package and import lines.

/** Where the saved poses come from: the phone's assets, the desktop's resources, or a folder in a test. */
interface PoseSource {
    /** manifest.json as text, or null when there is none. */
    fun manifest(): String?

    /** A sprite sheet by file name, or null when it is missing or cannot be read. */
    fun sheet(name: String): ImageBitmap?
}

/** The saved poses, read once: the manifest, and the sprite sheets as they are needed (the last few are kept). */
class PoseLibrary(val manifest: PoseManifest, private val source: PoseSource) {
    private val sheets = object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean = size > MAX_SHEETS
    }

    /** The sheet of [clip], read from the source the first time (null when it can't be). */
    fun sheet(clip: PoseClip): ImageBitmap? {
        synchronized(sheets) { sheets[clip.sheet] }?.let { return it }
        val loaded = source.sheet(clip.sheet) ?: return null
        synchronized(sheets) { sheets[clip.sheet] = loaded }
        return loaded
    }

    companion object {
        /** How many decoded sheets are kept (each is a few MB). */
        const val MAX_SHEETS = 6

        /** The library in [source], or null when it has no readable manifest. */
        fun load(source: PoseSource): PoseLibrary? = parsePoseManifest(source.manifest() ?: return null)?.let { PoseLibrary(it, source) }
    }
}

/** The saved poses for the companion; null (the default) means there are none, and the companion keeps its old picture. */
val LocalPoseLibrary = staticCompositionLocalOf<PoseLibrary?> { null }

/** The picture is drawn this fraction of the square it has, a little lower than the middle (the bust fades out at the bottom, so the head sits high in its sheet). */
private const val CELL_SCALE = 0.96f
private const val CELL_DROP = 0.05f

/**
 * The companion himself: [band] (null = asleep), [charged] (a gym day) and [damage] (bad habits this week) choose what he plays (see [poseSituation]); [cheer] and [slump], each asked while it is drawn and going from 1 down to 0
 * while it lasts, play the jump for joy or the "oops" through instead. With [animate] he moves (the clips play, rocking and trembling follow the look); without it he is a still picture of the first look — the tests draw him that way.
 */
@Composable
fun PoseAvatar(
    library: PoseLibrary,
    band: VitalityBand?,
    charged: Boolean,
    damage: Int,
    animate: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    cheer: () -> Float = { 0f },
    slump: () -> Float = { 0f },
    // Where the score sits inside his mood, 0 (the bottom of it) to 1 (the top); 0.5, the middle, leaves each look exactly as it was made. The picture then follows the score smoothly, not in six steps: lower, a little greyer and
    // darker; higher, a touch brighter (2026-12-01, "make the portrait show the health of that day").
    fine: Float = 0.5f,
) {
    val manifest = library.manifest
    val situation = poseSituation(band, charged, damage)
    var clockMs by remember { mutableLongStateOf(0L) }
    if (animate) {
        LaunchedEffect(Unit) {
            val start = withFrameMillis { it }
            var last = start
            while (true) {
                withFrameMillis { now ->
                    if (now - last >= 33) {
                        last = now
                        clockMs = now - start
                    }
                }
            }
        }
    }
    // The sheets he is about to need are read off the main thread, so the next look is there when it fades in.
    LaunchedEffect(situation) {
        withContext(Dispatchers.Default) {
            (manifest.playlist(situation) + manifest.playlist("CHEER") + manifest.playlist("SLUMP")).forEach { look -> manifest.clip(look.clip)?.let { library.sheet(it) } }
        }
    }
    val filters = remember { HashMap<String, ColorFilter?>() }
    Canvas(modifier.size(size)) {
        val box = this.size.minDimension
        val seconds = clockMs / 1000f
        val slumping = slump()
        val cheering = cheer()
        val shot: PoseShot? = when {
            slumping > 0f -> manifest.progressShot("SLUMP", 1f - slumping)
            cheering > 0f -> manifest.progressShot("CHEER", 1f - cheering)
            animate -> manifest.shotAt(situation, clockMs)
            else -> manifest.stillShot(situation)
        }
        if (shot != null) {
            shot.before?.let { drawPoseFrame(library, it, box, seconds, 1f - shot.blend, filters, fine) }
            drawPoseFrame(library, shot.now, box, seconds, if (shot.before != null) shot.blend else 1f, filters, fine)
            if (shot.before == null || shot.blend > 0.5f) shot.now.look.overlays.forEach { drawOverlay(it, box, seconds) }
        }
        val level = cloudLevel(damage)
        if (level > 0) drawCloud(box, level, seconds)
    }
}

/** One look as a still picture (its clip's still frame, dressed, with its extras at the moment 0): for galleries and tests. Draws nothing for a look that is not saved. */
@Composable
fun PoseStill(library: PoseLibrary, lookId: String, size: Dp, modifier: Modifier = Modifier, seconds: Float = 0f) {
    val manifest = library.manifest
    val look = manifest.looks.firstOrNull { it.id == lookId }
    val clip = look?.let { manifest.clip(it.clip) }
    val filters = remember { HashMap<String, ColorFilter?>() }
    Canvas(modifier.size(size)) {
        if (look != null && clip != null) {
            val box = this.size.minDimension
            drawPoseFrame(library, PoseFrame(look, clip, clip.still), box, seconds, 1f, filters, 0.5f)
            look.overlays.forEach { drawOverlay(it, box, seconds) }
        }
    }
}

/**
 * The colours of a look: [PoseLook.saturation], then the tint mixed in and the brightness, as one colour filter (null for a look left as it is). [fine] is where the score sits in his mood (see [PoseAvatar]): below the middle the
 * colour drains and darkens a little, above it the picture brightens a touch.
 */
private fun PoseLook.colourFilter(fine: Float = 0.5f): ColorFilter? {
    val d = fine.coerceIn(0f, 1f) - 0.5f
    val s = (saturation * (1f + 0.16f * d)).coerceIn(0f, 1f)
    val brightness = this.brightness * (1f + 0.08f * d)
    if (s == 1f && tintAmount == 0f && brightness == 1f) return null
    val tint = hexRgb(tint)
    fun scale(shift: Int): Float = brightness * ((1f - tintAmount) + tintAmount * (((tint shr shift) and 0xFF) / 255f))
    val rs = scale(16)
    val gs = scale(8)
    val bs = scale(0)
    val m = floatArrayOf(
        (0.213f + 0.787f * s) * rs, (0.715f - 0.715f * s) * rs, (0.072f - 0.072f * s) * rs, 0f, 0f,
        (0.213f - 0.213f * s) * gs, (0.715f + 0.285f * s) * gs, (0.072f - 0.072f * s) * gs, 0f, 0f,
        (0.213f - 0.213f * s) * bs, (0.715f - 0.715f * s) * bs, (0.072f + 0.928f * s) * bs, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    return ColorFilter.colorMatrix(ColorMatrix(m))
}

private fun DrawScope.drawPoseFrame(library: PoseLibrary, frame: PoseFrame, box: Float, seconds: Float, fade: Float, filters: HashMap<String, ColorFilter?>, fine: Float) {
    val sheet = library.sheet(frame.clip) ?: return
    val look = frame.look
    val size = library.manifest.frame
    val col = frame.index % library.manifest.cols
    val row = frame.index / library.manifest.cols
    val cell = box * CELL_SCALE
    val left = (box - cell) / 2f
    val top = (box - cell) / 2f + box * CELL_DROP
    val bob = look.bob * box * sin(seconds * 2f * PI.toFloat() / 2.4f)
    val tremble = if (look.shiver) box * 0.010f * sin(seconds * 40f) else 0f
    val tilt = look.tilt + look.sway * sin(seconds * 2f * PI.toFloat() / 3f)
    val filter = filters.getOrPut(look.id + "@" + (fine.coerceIn(0f, 1f) * 4f).roundToInt()) { look.colourFilter((fine.coerceIn(0f, 1f) * 4f).roundToInt() / 4f) }
    val draw: DrawScope.() -> Unit = {
        drawImage(
            image = sheet,
            srcOffset = IntOffset(col * size, row * size),
            srcSize = IntSize(size, size),
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(cell.roundToInt(), cell.roundToInt()),
            alpha = (look.alpha * fade).coerceIn(0f, 1f),
            colorFilter = filter,
            filterQuality = FilterQuality.Medium,
        )
    }
    if (tilt == 0f && bob == 0f && tremble == 0f) {
        draw()
    } else {
        withTransform({
            translate(left = tremble, top = bob)
            rotate(degrees = tilt, pivot = Offset(box / 2f, box * 0.62f))
        }, draw)
    }
}

private fun DrawScope.drawOverlay(name: String, box: Float, seconds: Float) {
    when (name) {
        "zzz" -> overlayZzz(box, seconds)
        "sweat" -> overlaySweat(box, seconds)
        "dizzy" -> overlayDizzy(box, seconds)
        "hearts" -> overlayHearts(box, seconds)
        "steam" -> overlaySteam(box, seconds)
        "anger" -> overlayAnger(box, seconds)
    }
}

private val ZColour = Color(0xFFDDE6FF)
private val SweatColour = Color(0xFF8FD3FF)
private val StarColour = Color(0xFFF2C94C)
private val HeartColour = Color(0xFFFF5C8A)
private val SteamColour = Color(0xFFE9ECF4)
private val AngerColour = Color(0xFFFF4D4F)
private val CloudColour = Color(0xFF4A5060)
private val RainColour = Color(0xFF7FB8FF)
private val LightningColour = Color(0xFFF2C94C)

/** A Z drawn as three strokes, [s] across. */
private fun DrawScope.drawZ(at: Offset, s: Float, color: Color) {
    val p = Path().apply {
        moveTo(at.x - s / 2f, at.y - s / 2f)
        lineTo(at.x + s / 2f, at.y - s / 2f)
        lineTo(at.x - s / 2f, at.y + s / 2f)
        lineTo(at.x + s / 2f, at.y + s / 2f)
    }
    drawPath(p, color, style = Stroke(width = max(1.5f, s * 0.24f), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Three Zs rising from his head one after the other, growing as they go and fading at the top. */
private fun DrawScope.overlayZzz(box: Float, t: Float) {
    repeat(3) { i ->
        val ph = (t * 0.30f + i / 3f) % 1f
        val s = box * (0.055f + 0.05f * ph)
        drawZ(Offset(box * (0.64f + 0.15f * ph), box * (0.30f - 0.24f * ph)), s, ZColour.copy(alpha = 0.9f * sin(PI.toFloat() * ph).coerceAtLeast(0f)))
    }
}

/** A drop of about [r] across with its point up. */
private fun DrawScope.drop(c: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(c.x, c.y - r * 2.2f)
        cubicTo(c.x + r * 0.2f, c.y - r * 1.2f, c.x + r, c.y - r * 0.5f, c.x + r, c.y + r * 0.2f)
        cubicTo(c.x + r, c.y + r * 1.2f, c.x - r, c.y + r * 1.2f, c.x - r, c.y + r * 0.2f)
        cubicTo(c.x - r, c.y - r * 0.5f, c.x - r * 0.2f, c.y - r * 1.2f, c.x, c.y - r * 2.2f)
        close()
    }
    drawPath(p, color)
}

/** Beads of sweat running down at his temples. */
private fun DrawScope.overlaySweat(box: Float, t: Float) {
    val a = (t * 0.45f) % 1f
    val b = (t * 0.45f + 0.5f) % 1f
    drop(Offset(box * 0.69f, box * (0.20f + 0.15f * a)), box * 0.030f, SweatColour.copy(alpha = 0.95f * (1f - a * a)))
    drop(Offset(box * 0.31f, box * (0.25f + 0.12f * b)), box * 0.024f, SweatColour.copy(alpha = 0.9f * (1f - b * b)))
}

/** A four-pointed star [s] from its middle to each point. */
private fun DrawScope.starShape(at: Offset, s: Float, color: Color) {
    val p = Path().apply {
        moveTo(at.x, at.y - s)
        lineTo(at.x + s * 0.28f, at.y - s * 0.28f)
        lineTo(at.x + s, at.y)
        lineTo(at.x + s * 0.28f, at.y + s * 0.28f)
        lineTo(at.x, at.y + s)
        lineTo(at.x - s * 0.28f, at.y + s * 0.28f)
        lineTo(at.x - s, at.y)
        lineTo(at.x - s * 0.28f, at.y - s * 0.28f)
        close()
    }
    drawPath(p, color)
}

/** Stars going round his head. */
private fun DrawScope.overlayDizzy(box: Float, t: Float) {
    repeat(3) { i ->
        val angle = t * 3.2f + i * (2f * PI.toFloat() / 3f)
        starShape(Offset(box * 0.50f + box * 0.27f * cos(angle), box * 0.15f + box * 0.055f * sin(angle)), box * 0.045f, StarColour.copy(alpha = if (sin(angle) > 0f) 1f else 0.55f))
    }
}

/** A heart about [s] across. */
private fun DrawScope.heart(c: Offset, s: Float, color: Color) {
    val p = Path().apply {
        moveTo(c.x, c.y + s * 0.9f)
        cubicTo(c.x - s * 1.6f, c.y - s * 0.1f, c.x - s * 0.9f, c.y - s * 1.2f, c.x, c.y - s * 0.4f)
        cubicTo(c.x + s * 0.9f, c.y - s * 1.2f, c.x + s * 1.6f, c.y - s * 0.1f, c.x, c.y + s * 0.9f)
        close()
    }
    drawPath(p, color)
}

/** Hearts floating up beside his head (not over his face). */
private fun DrawScope.overlayHearts(box: Float, t: Float) {
    repeat(3) { i ->
        val ph = (t * 0.40f + i / 3f) % 1f
        val x = box * (0.66f + 0.11f * i) + box * 0.02f * sin(t * 2f + i)
        heart(Offset(x, box * (0.36f - 0.32f * ph)), box * (0.035f + 0.015f * (i % 2)), HeartColour.copy(alpha = 0.95f * sin(PI.toFloat() * ph).coerceAtLeast(0f)))
    }
}

/** Puffs of steam rising from the sides of his head: each a little cloud of three circles that grows and fades as it goes up. */
private fun DrawScope.overlaySteam(box: Float, t: Float) {
    repeat(4) { i ->
        val ph = (t * 0.7f + i * 0.25f) % 1f
        val side = if (i % 2 == 0) 0.20f else 0.80f
        val centre = Offset(box * side + box * 0.02f * sin(t * 3f + i), box * (0.26f - 0.20f * ph))
        val r = box * (0.018f + 0.030f * ph)
        val colour = SteamColour.copy(alpha = 0.6f * (1f - ph))
        drawCircle(colour, radius = r, center = centre)
        drawCircle(colour, radius = r * 0.8f, center = Offset(centre.x - r * 0.9f, centre.y + r * 0.4f))
        drawCircle(colour, radius = r * 0.8f, center = Offset(centre.x + r * 0.9f, centre.y + r * 0.4f))
    }
}

/** The red anger mark (four curved strokes round a gap) at the corner of his forehead, throbbing. */
private fun DrawScope.overlayAnger(box: Float, t: Float) {
    val pulse = 1f + 0.16f * sin(t * 9f)
    val r = box * 0.042f * pulse
    val centre = Offset(box * 0.72f, box * 0.16f)
    repeat(4) { i ->
        drawArc(AngerColour, startAngle = i * 90f + 12f, sweepAngle = 66f, useCenter = false, topLeft = Offset(centre.x - r, centre.y - r), size = androidx.compose.ui.geometry.Size(2f * r, 2f * r), style = Stroke(width = max(1.8f, box * 0.014f), cap = StrokeCap.Round))
    }
}

/** The rain cloud over him for [level] 1 to 4: darker and with more rain each step, and at 4 a flash of lightning. */
private fun DrawScope.drawCloud(box: Float, level: Int, t: Float) {
    val cloud = CloudColour.copy(alpha = 0.50f + 0.10f * level)
    val cx = box * 0.5f
    val cy = box * 0.055f
    drawCircle(cloud, radius = box * 0.075f, center = Offset(cx - box * 0.14f, cy + box * 0.015f))
    drawCircle(cloud, radius = box * 0.10f, center = Offset(cx, cy))
    drawCircle(cloud, radius = box * 0.08f, center = Offset(cx + box * 0.14f, cy + box * 0.015f))
    drawRect(cloud, topLeft = Offset(cx - box * 0.14f, cy + box * 0.015f), size = androidx.compose.ui.geometry.Size(box * 0.28f, box * 0.06f))
    val drops = level * 2
    repeat(drops) { i ->
        val ph = (t * 1.3f + i * 0.37f) % 1f
        val x = cx - box * 0.13f + box * 0.26f * (i + 0.5f) / drops
        val y = cy + box * 0.08f + box * 0.17f * ph
        drawLine(RainColour.copy(alpha = 0.9f * (1f - ph)), Offset(x, y), Offset(x - box * 0.006f, y + box * 0.04f), strokeWidth = max(1.5f, box * 0.012f), cap = StrokeCap.Round)
    }
    if (level >= 4 && (t * 2f) % 1f < 0.35f) {
        val p = Path().apply {
            moveTo(cx + box * 0.02f, cy + box * 0.07f)
            lineTo(cx - box * 0.03f, cy + box * 0.15f)
            lineTo(cx + box * 0.005f, cy + box * 0.15f)
            lineTo(cx - box * 0.04f, cy + box * 0.24f)
            lineTo(cx + box * 0.05f, cy + box * 0.13f)
            lineTo(cx + box * 0.015f, cy + box * 0.13f)
            close()
        }
        drawPath(p, LightningColour)
    }
}
