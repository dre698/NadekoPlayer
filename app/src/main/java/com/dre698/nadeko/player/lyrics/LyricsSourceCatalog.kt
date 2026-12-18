package com.dre698.nadeko.player.lyrics

/**
 * The fixed set of lyrics sources the user can prioritize, kept in sync with what
 * [LyricsSources] (the online providers) and [LyricsRepository] (the local sidecar file) actually
 * implement. The settings screen only ever lists and reorders these entries — it can never offer
 * a source that isn't really wired up in the code.
 */
object LyricsSourceCatalog {
    data class Entry(val id: String, val label: String, val subtitle: String)

    const val SAVED = "saved"
    const val LOCAL = "local"
    const val APPLE = "apple"
    const val BETTER_LYRICS = "better_lyrics"
    const val BINIMUM = "binimum"
    const val LYRICS_PLUS = "lyricsplus"
    const val LRCMUX = "lrcmux"
    const val LRCLIB = "lrclib"

    /** Providers gated by the "Prefer word-synced lyrics" switch, which still turns TTML lookups off entirely. */
    val TTML_IDS: Set<String> = setOf(APPLE, BETTER_LYRICS, BINIMUM, LYRICS_PLUS)

    val ENTRIES: List<Entry> = listOf(
        Entry(SAVED, "Saved lyrics", "Lyrics you imported or kept for a song"),
        Entry(LOCAL, "Local file", "A .ttml/.lrc file next to the song"),
        Entry(APPLE, "Apple Music", "TTML, usually word-synced"),
        Entry(BETTER_LYRICS, "Better Lyrics", "TTML, usually word-synced"),
        Entry(BINIMUM, "Binimum", "TTML, word- or line-synced"),
        Entry(LYRICS_PLUS, "LyricsPlus", "TTML, word- or line-synced"),
        Entry(LRCMUX, "LRCMUX", "JSON, word- or line-synced"),
        Entry(LRCLIB, "LRCLIB", "LRC, line-synced; per-word on some tracks"),
    )

    val IDS: Set<String> = ENTRIES.map { it.id }.toSet()
    val DEFAULT_ORDER: List<String> = ENTRIES.map { it.id }

    private val byId = ENTRIES.associateBy { it.id }

    fun entry(id: String): Entry? = byId[id]

    /**
     * [saved] with unknown ids dropped and duplicates removed, then any catalog entry it's
     * missing appended at the end — so a stale/cleared setting, or a provider added by a later
     * update, still ends up in the race instead of silently disappearing.
     */
    fun normalize(saved: List<String>): List<String> {
        val known = saved.filter { it in IDS }.distinct()
        // Saved lyrics used to always win, so an order stored before this entry existed keeps them first.
        val withSaved = if (SAVED in known) known else listOf(SAVED) + known
        return withSaved + DEFAULT_ORDER.filter { it !in withSaved }
    }
}
