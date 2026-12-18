package com.dre698.nadeko.player.stream

/**
 * How much a stream may cost. Low and Medium only ever use YouTube Music (Low caps the Opus bitrate);
 * Lossless asks the user's addons first and falls back to YouTube Music when none has the song.
 */
enum class AudioQuality(
    val key: String,
    val label: String,
    val maxKbps: Int,
    val detail: String,
    val hourly: String,
) {
    LOW("low", "Low", 64, "About 64 kbps, smallest data use", "29 MB/hr"),
    MEDIUM("medium", "Medium", Int.MAX_VALUE, "Best YouTube Opus, about 171 kbps", "77 MB/hr"),
    LOSSLESS("lossless", "Lossless", Int.MAX_VALUE, "Your addons first, bit-exact where they have it. Falls back to YouTube", "300+ MB/hr"),
    ;

    /** Whether the addons are asked before YouTube. */
    val asksAddons: Boolean get() = this == LOSSLESS

    companion object {
        fun fromKey(key: String?, default: AudioQuality): AudioQuality = entries.firstOrNull { it.key == key } ?: default
    }
}

/**
 * What a stream is, as far as its source said. Nulls mean "not stated"; the decoder's own numbers
 * (see PlayerController.audioFormat) win over these for the sample rate and codec once playback starts.
 */
data class StreamFormat(
    val codec: String? = null,
    val kbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val lossless: Boolean = false,
    /** "YouTube Music" or the addon's name. */
    val source: String = "YouTube Music",
)
