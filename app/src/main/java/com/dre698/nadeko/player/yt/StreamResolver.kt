package com.dre698.nadeko.player.yt

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/** Turns a video id into a direct audio URL with NewPipeExtractor. URLs expire, so they are cached for a few hours only. */
object StreamResolver {
    private const val TTL_MS = 4L * 3600 * 1000
    private val cache = ConcurrentHashMap<String, Pair<String, Long>>()
    @Volatile private var ready = false

    private fun init() {
        if (ready) return
        synchronized(this) {
            if (!ready) {
                NewPipe.init(HttpDownloader)
                ready = true
            }
        }
    }

    fun resolve(videoId: String): String {
        cache[videoId]?.let { (url, at) -> if (System.currentTimeMillis() - at < TTL_MS) return url }
        init()
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
        val best = info.audioStreams.filter { it.isUrl }.maxByOrNull { it.averageBitrate }
            ?: throw IOException("No audio stream for $videoId")
        val url = best.content
        cache[videoId] = url to System.currentTimeMillis()
        return url
    }

    private object HttpDownloader : Downloader() {
        override fun execute(request: Request): Response {
            val c = URL(request.url()).openConnection() as HttpURLConnection
            try {
                c.requestMethod = request.httpMethod()
                c.connectTimeout = 15_000
                c.readTimeout = 20_000
                c.setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0",
                )
                for ((k, values) in request.headers()) {
                    c.setRequestProperty(k, values.firstOrNull().orEmpty())
                    for (v in values.drop(1)) c.addRequestProperty(k, v)
                }
                request.dataToSend()?.let {
                    c.doOutput = true
                    c.outputStream.use { out -> out.write(it) }
                }
                val code = c.responseCode
                if (code == 429) throw ReCaptchaException("reCaptcha challenge requested", request.url())
                val stream = if (code in 200..399) c.inputStream else c.errorStream
                val body = stream?.use { it.readBytes() }?.toString(Charsets.UTF_8).orEmpty()
                return Response(code, c.responseMessage.orEmpty(), c.headerFields.filterKeys { it != null }, body, c.url.toString())
            } finally {
                c.disconnect()
            }
        }
    }
}
