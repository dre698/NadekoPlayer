package com.dre698.yuki.player.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.dre698.yuki.player.data.Song

/** Shares a YouTube Music song as a link, and a song on the device as the audio file itself. */
fun shareSong(context: Context, song: Song) {
    val send = Intent(Intent.ACTION_SEND)
    if (song.videoId != null) {
        send.type = "text/plain"
        send.putExtra(Intent.EXTRA_TEXT, "${song.title} - ${song.artist}\nhttps://music.youtube.com/watch?v=${song.videoId}")
    } else {
        send.type = "audio/*"
        send.putExtra(Intent.EXTRA_STREAM, song.uri)
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(send, song.title)
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}

/** Shares several songs on the device at once, as the audio files themselves. */
fun shareSongs(context: Context, songs: List<Song>) {
    val local = songs.filter { it.videoId == null }
    if (local.size == 1) return shareSong(context, local.first())
    if (local.isEmpty()) return
    val send = Intent(Intent.ACTION_SEND_MULTIPLE)
    send.type = "audio/*"
    send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(local.map { it.uri }))
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val chooser = Intent.createChooser(send, null)
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}
