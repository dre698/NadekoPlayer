package com.dre698.nadeko.player.playback.eq

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

enum class FilterKind { BELL, LOW_SHELF, HIGH_SHELF }

/** A filter's shape and where on the spectrum it sits. */
class FilterSlot(val kind: FilterKind, val frequencyHz: Float)

/**
 * The seven filters of the equalizer. The two ends are shelves, so "more bass" lifts everything below the corner
 * instead of one narrow bell; the five between are bells about 1.3 octaves apart, wide enough to overlap.
 */
object EqLayout {
    val BANDS_HZ = floatArrayOf(60f, 150f, 400f, 1_000f, 2_500f, 6_000f, 14_000f)
    val LABELS = listOf("60", "150", "400", "1k", "2.5k", "6k", "14k")
    const val COUNT = 7
    const val Q = 1.0f

    /** How far a slider travels either way, in dB. */
    const val RANGE_DB = 12f

    /** Slider resolution in dB. */
    const val STEP_DB = 0.5f

    val slots: List<FilterSlot> = BANDS_HZ.mapIndexed { index, hz ->
        val kind = when (index) {
            0 -> FilterKind.LOW_SHELF
            BANDS_HZ.lastIndex -> FilterKind.HIGH_SHELF
            else -> FilterKind.BELL
        }
        FilterSlot(kind, hz)
    }
}

/** The sliders rendered as filter gains, plus the make-up attenuation they need. */
class EqCurve(val gainsDb: FloatArray, val preampDb: Float) {
    companion object {
        val FLAT = EqCurve(FloatArray(EqLayout.COUNT), 0f)

        fun of(gainsDb: FloatArray): EqCurve = EqCurve(gainsDb, preampFor(gainsDb))
    }
}

fun manualCurve(bandsDb: List<Float>): EqCurve {
    val gains = FloatArray(EqLayout.COUNT) { bandsDb.getOrElse(it) { 0f }.coerceIn(-EqLayout.RANGE_DB, EqLayout.RANGE_DB) }
    return EqCurve.of(gains)
}

/** Summed response of the whole cascade at [hz], in dB (decibels add through a cascade). Used for the graph too. */
fun responseDb(gainsDb: List<Float>, hz: Float): Float {
    var sum = 0f
    for (slot in 0 until EqLayout.COUNT) {
        sum += sectionGainDb(EqLayout.slots[slot], gainsDb.getOrElse(slot) { 0f }, EqLayout.Q, hz)
    }
    return sum
}

/**
 * Half of the curve's peak boost, taken back as attenuation. Taking all of it would make every boost read as
 * "everything else got quieter"; the remaining overs are rare and short, and the processor's limiter catches them.
 */
private fun preampFor(gainsDb: FloatArray): Float {
    var peak = 0f
    val list = gainsDb.toList()
    for (point in 0 until RESPONSE_POINTS) {
        val hz = 20f * 1_000f.pow(point / (RESPONSE_POINTS - 1f))
        val sum = responseDb(list, hz)
        if (sum > peak) peak = sum
    }
    return -peak * MAKEUP_FRACTION
}

/** One section's magnitude response at [hz], in dB (the analog prototype the processor's filters realise). */
internal fun sectionGainDb(slot: FilterSlot, gainDb: Float, q: Float, hz: Float): Float {
    if (abs(gainDb) < 0.01f) return 0f
    val a = 10.0.pow(gainDb / 40.0)
    val a2 = a * a
    val x = (hz / slot.frequencyHz).toDouble()
    val x2 = x * x
    val qq = (q * q).toDouble()
    val magnitude = when (slot.kind) {
        FilterKind.BELL -> {
            val flat = (1 - x2) * (1 - x2)
            sqrt((flat + x2 * a2 / qq) / (flat + x2 / (a2 * qq)))
        }
        FilterKind.LOW_SHELF -> {
            val common = x2 * a / qq
            a * sqrt(((a - x2) * (a - x2) + common) / ((1 - a * x2) * (1 - a * x2) + common))
        }
        FilterKind.HIGH_SHELF -> {
            val common = x2 * a / qq
            a * sqrt(((1 - a * x2) * (1 - a * x2) + common) / ((a - x2) * (a - x2) + common))
        }
    }
    return (20.0 * log10(magnitude)).toFloat()
}

private const val MAKEUP_FRACTION = 0.5f
private const val RESPONSE_POINTS = 96

/** Built-in starting points, one gain per band of [EqLayout]. Deliberately modest: every dB of boost costs headroom. */
enum class EqPreset(val title: String, vararg val bandsDb: Float) {
    FLAT("Flat", 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    BASS_BOOST("Bass boost", 6f, 4f, 1.5f, 0f, 0f, 0f, 0f),
    BASS_CUT("Bass cut", -6f, -4f, -1.5f, 0f, 0f, 0f, 0f),
    TREBLE_BOOST("Treble boost", 0f, 0f, 0f, 0f, 1.5f, 3.5f, 5f),
    TREBLE_CUT("Treble cut", 0f, 0f, 0f, 0f, -1.5f, -3.5f, -5f),
    VOCAL("Vocal", -3f, -1.5f, 1f, 3.5f, 3f, 1f, -1f),
    ACOUSTIC("Acoustic", 3f, 1.5f, 0f, 1.5f, 2.5f, 2f, 1f),
    LOUDNESS("Loudness", 6f, 3.5f, 0f, -1.5f, -1f, 2f, 5f),
    ELECTRONIC("Electronic", 5f, 3f, -1f, 0f, 1f, 3f, 4f),
    ROCK("Rock", 4f, 2.5f, -1f, -1.5f, 1f, 3f, 3.5f),
    HIP_HOP("Hip hop", 6f, 4f, 0.5f, -1f, 0.5f, 2f, 2.5f),
    JAZZ("Jazz", 3f, 1.5f, 0f, 1f, 1.5f, 2f, 2.5f),
    CLASSICAL("Classical", 3f, 2f, 0f, 0f, 1f, 2.5f, 3f),
    SMALL_SPEAKERS("Small speakers", 5f, 4f, 2f, 0.5f, 0f, -1f, -2f),
    LATE_NIGHT("Late night", 3f, 1f, 0f, 1.5f, 1f, -1f, -3f),
    ;

    val bands: List<Float> get() = bandsDb.toList()
}

/** Reading and writing the equalizer's settings, which are stored as plain strings. */
object EqStore {
    val FLAT_BANDS: List<Float> = List(EqLayout.COUNT) { 0f }

    fun parseBands(raw: String): List<Float> {
        val parsed = raw.split(',').mapNotNull { it.trim().toFloatOrNull() }
        return List(EqLayout.COUNT) { parsed.getOrElse(it) { 0f }.coerceIn(-EqLayout.RANGE_DB, EqLayout.RANGE_DB) }
    }

    fun encodeBands(bands: List<Float>): String = bands.joinToString(",") { "%.1f".format(java.util.Locale.ROOT, it) }

    fun parseCustom(raw: String): Map<String, List<Float>> = runCatching {
        val o = JSONObject(raw)
        val out = LinkedHashMap<String, List<Float>>()
        o.keys().forEach { name ->
            val arr = o.getJSONArray(name)
            out[name] = List(EqLayout.COUNT) { i -> arr.optDouble(i, 0.0).toFloat() }
        }
        out
    }.getOrDefault(emptyMap())

    fun encodeCustom(presets: Map<String, List<Float>>): String {
        val o = JSONObject()
        presets.forEach { (name, bands) -> o.put(name, JSONArray(bands.map { it.toDouble() })) }
        return o.toString()
    }

    fun sameBands(a: List<Float>, b: List<Float>): Boolean =
        a.size == b.size && a.indices.all { abs(a[it] - b[it]) < 0.05f }
}
