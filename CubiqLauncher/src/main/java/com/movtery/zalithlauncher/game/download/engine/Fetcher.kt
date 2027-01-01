/*
 * Zalith Launcher 2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.game.download.engine

import com.movtery.zalithlauncher.path.URL_USER_AGENT
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "Fetcher"

/** 响应的状态码、最终地址与响应头集合（键不区分大小写） */
class ResponseInfo(
    val code: Int,
    val url: URL,
    headers: Map<String, List<String>>
) {
    private val values: Map<String, String> = headers.entries
        .associate { it.key.lowercase() to it.value.first() }

    fun header(name: String): String? = values[name.lowercase()]

    fun headerAsLong(name: String): Long = header(name)?.trim()?.toLongOrNull() ?: -1L

    companion object {
        /**
         * 按索引枚举响应头
         */
        fun of(code: Int, url: URL, connection: HttpURLConnection): ResponseInfo {
            val headers = LinkedHashMap<String, MutableList<String>>()
            var index = 0
            while (true) {
                val value = connection.getHeaderField(index) ?: break
                val name = connection.getHeaderFieldKey(index)
                if (!name.isNullOrEmpty()) {
                    headers.getOrPut(name) { mutableListOf() }.add(value)
                }
                index++
            }
            return ResponseInfo(code, url, headers)
        }
    }
}

/** 响应体传输编码；支持 gzip 与 deflate 压缩 */
enum class ContentEncoding {
    IDENTITY, GZIP, DEFLATE;

    fun wrap(input: InputStream): InputStream = when (this) {
        GZIP -> GZIPInputStream(input)
        DEFLATE -> java.util.zip.InflaterInputStream(input)
        IDENTITY -> input
    }

    companion object {
        fun fromHeaders(response: ResponseInfo): ContentEncoding {
            val encoding = response.header("content-encoding") ?: return IDENTITY
            return when {
                encoding.isEmpty() || encoding.equals("identity", ignoreCase = true) -> IDENTITY
                encoding.equals("gzip", ignoreCase = true) -> GZIP
                encoding.equals("deflate", ignoreCase = true) -> DEFLATE
                else -> IDENTITY
            }
        }
    }
}

/**
 * Range 续传的资格上下文：只有 200 OK + accept-ranges: bytes + identity 编码 + 已知长度，
 * 且携带强 ETag 或 Last-Modified 的响应才具备续传资格。
 */
class ResumeContext private constructor(
    private val url: URL,
    private val contentLength: Long,
    private val strongETag: String?,
    private val lastModified: String?
) {
    /** 未压缩口径的已收字节，与 Content-Range 的起点语义对齐 */
    var countUncompressed = 0L
        private set

    fun addBytes(count: Long) {
        countUncompressed += count
    }

    fun ifRange(): String? = strongETag ?: lastModified?.takeIf { it.isNotBlank() }

    /** 206 响应是否与既有分段匹配：校验长度、验证器与 Content-Range 的逐字段一致性 */
    fun canResume(code: Int, response: ResponseInfo): Boolean {
        if (code != HttpURLConnection.HTTP_PARTIAL) return false
        if (ContentEncoding.fromHeaders(response) != ContentEncoding.IDENTITY) return false

        val bodyLength = response.headerAsLong("content-length")
        if (contentLength != bodyLength + countUncompressed) return false

        if (strongETag != null) {
            val responseETag = response.header("etag")
            if (!responseETag.isNullOrBlank() && strongETag != responseETag) return false
        } else if (!lastModified.isNullOrBlank()) {
            val responseLastModified = response.header("last-modified").orEmpty()
            if (responseLastModified.isNotBlank() && lastModified != responseLastModified) return false
        } else if (url != response.url) {
            return false
        }

        val match = CONTENT_RANGE_PATTERN.find(response.header("content-range").orEmpty())
            ?: return false
        val (start, end, total) = match.destructured
        val startValue = start.toLongOrNull() ?: return false
        val endValue = end.toLongOrNull() ?: return false
        val totalValue = total.toLongOrNull() ?: return false

        if (startValue != countUncompressed || endValue < startValue || totalValue != contentLength) {
            return false
        }
        return endValue - startValue + 1 == bodyLength
    }

    fun hasPartialContent(): Boolean = countUncompressed in 1 until contentLength

    companion object {
        private val CONTENT_RANGE_PATTERN = Regex("""bytes ([0-9]+)-([0-9]+)/([0-9]+)""")

        fun of(response: ResponseInfo): ResumeContext? {
            if (response.code != HttpURLConnection.HTTP_OK) return null
            if (!response.header("accept-ranges").orEmpty().equals("bytes", ignoreCase = true)) return null
            if (ContentEncoding.fromHeaders(response) != ContentEncoding.IDENTITY) return null

            val contentLength = response.headerAsLong("content-length")
            if (contentLength < 0) return null

            val eTag = response.header("etag")
            val strongETag = eTag?.takeIf { it.isNotBlank() && !it.startsWith("W/", ignoreCase = true) }
            val lastModified = response.header("last-modified").orEmpty()
            if (strongETag == null && lastModified.isBlank() && contentLength <= 0L) return null

            return ResumeContext(response.url, contentLength, strongETag, lastModified)
        }
    }
}

/** 单个候选源重试耗尽后的失败包装 */
class DownloadException(
    val url: String,
    cause: Throwable
) : IOException("Unable to download $url, ${cause.message}", cause)

/** 下载内容的校验和与声明不符 */
class ChecksumMismatchException(
    val algorithm: String,
    val expected: String,
    val actual: String
) : IOException("Checksum mismatch ($algorithm): expected=$expected, actual=$actual")

/**
 * [Modified from HMCL FetchTask](https://github.com/HMCL-dev/HMCL/blob/59bcc7fe/HMCLCore/src/main/java/org/jackhuang/hmcl/task/FetchTask.java)
 *
 * 候选源顺序下载的核心实现：单源内至多重试 [DEFAULT_RETRY] 次（间隔 200ms），
 * 手动跟随重定向（上限 20 跳），Range 断点续传（强校验），连接与读取超时 10s；
 * 4xx 视为该源无货（不重试、立即换下一候选），写盘损坏从头重试且不消耗重试次数。
 */
object Fetcher {
    const val DEFAULT_RETRY = 4

    private const val CONNECT_TIMEOUT_MILLIS = 15_000
    private const val READ_TIMEOUT_MILLIS = 30_000
    private const val MAX_REDIRECTS = 20
    private const val RETRY_BACKOFF_MILLIS = 500L
    private const val BUFFER_SIZE = 128 * 1024
    /** Initial grace period before evaluating mirror throughput. */
    private const val SLOW_SOURCE_GRACE_MILLIS = 4_000L
    /** Sustained low-speed threshold (bytes/sec) before switching to another candidate mirror. */
    private const val SLOW_SOURCE_MIN_BPS = 16L * 1024L
    /** Duration a candidate mirror must remain below [SLOW_SOURCE_MIN_BPS] before failover. */
    private const val SLOW_SOURCE_STALL_MILLIS = 8_000L
    /** Extra reconnect attempts allowed when downloading from the final candidate source. */
    private const val LAST_SOURCE_EXTRA_RETRIES = 2

    /** Exception signaling that a candidate mirror is too slow and another mirror should be tried. */
    private class SlowSourceException(message: String) : IOException(message)

    /**
     * 按候选源顺序下载文件；全部候选耗尽后抛 [AllSourcesFailedException]，
     * message 内含每个源，因果链保留最后一次失败。
     *
     * @param onBytes 每次成功落盘的增量字节回调（未压缩口径）
     */
    suspend fun downloadFile(
        urls: List<String>,
        targetFile: File,
        sha1: String? = null,
        retry: Int = DEFAULT_RETRY,
        onBytes: (Long) -> Unit = {}
    ) {
        require(urls.isNotEmpty()) { "At least one URL is required" }
        require(retry > 0) { "Retry count must be greater than 0" }

        val failures = mutableListOf<DownloadException>()
        for ((index, candidate) in urls.withIndex()) {
            val isLastCandidate = index == urls.lastIndex
            val abortIfSlow = !isLastCandidate
            val extraReconnects = if (isLastCandidate) LAST_SOURCE_EXTRA_RETRIES else 0
            val url = try {
                URL(candidate)
            } catch (e: Exception) {
                failures += DownloadException(candidate, IOException("Invalid URL", e))
                continue
            }
            try {
                downloadCandidate(url, targetFile, sha1, retry, abortIfSlow, extraReconnects, onBytes)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: DownloadException) {
                Logger.warning(TAG, "Candidate source failed: $candidate", e)
                failures += e
            }
        }

        val last = failures.removeAt(failures.lastIndex)
        failures.forEach { last.addSuppressed(it) }
        val detail = urls.joinToString(separator = "\n") { "- $it" }
        throw AllSourcesFailedException("All ${urls.size} candidate source(s) failed:\n$detail", last)
    }

    /** 单个候选源的跨尝试状态：落盘上下文与续传资格在重试间延续 */
    private class CandidateState {
        var sink: FileSink? = null
        var resume: ResumeContext? = null

        /** 丢弃落盘上下文：关闭并删除临时文件 */
        fun discardSink() {
            val current = sink
            if (current != null) {
                runCatching { current.close() }
                sink = null
            }
        }
    }

    private enum class AttemptResult { DONE, RESTART_FREE }

    private suspend fun downloadCandidate(
        url: URL,
        targetFile: File,
        sha1: String?,
        retry: Int,
        abortIfSlow: Boolean,
        extraReconnects: Int,
        onBytes: (Long) -> Unit
    ) {
        val state = CandidateState()
        val exceptions = mutableListOf<Exception>()
        var retryLimit = retry
        var retryTime = 0
        var extraUsed = 0
        try {
            while (retryTime < retryLimit) {
                currentCoroutineContext().ensureActive()
                val attempt = retryTime
                retryTime++
                val startTime = System.currentTimeMillis()
                Logger.info(TAG, "Download started: $url (attempt ${attempt + 1}/$retryLimit)")

                try {
                    val result = runInterruptible(Dispatchers.IO) {
                        attempt(url, targetFile, sha1, state, onBytes, attempt + 1, retryLimit, startTime, abortIfSlow)
                    }
                    if (result == AttemptResult.DONE) return
                    //续传失效或 416：从头重来且不消耗重试次数
                    retryLimit++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: SlowSourceException) {
                    Logger.warning(TAG, "[Fetcher] host=${url.host} too slow, switching mirror: ${e.message}")
                    throw DownloadException(url.toString(), e)
                } catch (e: HttpResultException) {
                    val elapsed = System.currentTimeMillis() - startTime
                    val received = state.resume?.countUncompressed ?: 0L
                    Logger.warning(TAG, "[Fetcher] host=${url.host}, code=${e.code}, expected=-1, received=$received, elapsed=${elapsed}ms, attempt=${attempt + 1}/$retryLimit, error=${e.message}")
                    if (e.code in 400..499) throw DownloadException(url.toString(), e)
                    exceptions += e
                    if (attempt < retryLimit - 1) {
                        val backoff = (RETRY_BACKOFF_MILLIS * (1L shl attempt.coerceAtMost(4))).milliseconds
                        delay(backoff)
                    }
                } catch (e: Exception) {
                    val elapsed = System.currentTimeMillis() - startTime
                    val received = state.resume?.countUncompressed ?: 0L
                    val sanitizedError = e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")
                    Logger.warning(TAG, "[Fetcher] host=${url.host}, code=-1, expected=-1, received=$received, elapsed=${elapsed}ms, attempt=${attempt + 1}/$retryLimit, error=$sanitizedError")
                    exceptions += e
                    // On the final candidate source, allow bounded extra reconnects for transient
                    // network/IO failures, while respecting the caller's retry cap for checksum errors.
                    if (e !is ChecksumMismatchException && retryTime >= retryLimit && extraUsed < extraReconnects) {
                        extraUsed++
                        retryLimit++
                    }
                    if (attempt < retryLimit - 1) {
                        val backoff = (RETRY_BACKOFF_MILLIS * (1L shl attempt.coerceAtMost(4))).milliseconds
                        delay(backoff)
                    }
                }
            }
        } finally {
            state.discardSink()
        }

        val last = exceptions.lastOrNull() ?: IOException("No exceptions")
        exceptions.dropLast(1).forEach { last.addSuppressed(it) }
        throw DownloadException(url.toString(), last)
    }

    /** 一次完整尝试：手动跟随重定向、处理续传握手、流式落盘并提交。阻塞执行，取消依赖线程中断 */
    private fun attempt(
        url: URL,
        targetFile: File,
        sha1: String?,
        state: CandidateState,
        onBytes: (Long) -> Unit,
        attemptNumber: Int = 1,
        maxAttempts: Int = DEFAULT_RETRY,
        startTime: Long = System.currentTimeMillis(),
        abortIfSlow: Boolean = false
    ): AttemptResult {
        var redirects: MutableList<URL>? = null

        val headers = linkedMapOf("accept-encoding" to "gzip", "connection" to "keep-alive")
        val resumeRequested = state.resume?.hasPartialContent() == true
        if (resumeRequested) {
            val resume = state.resume!!
            headers["range"] = "bytes=${resume.countUncompressed}-"
            resume.ifRange()?.let { headers["if-range"] = it }
        }

        var currentUri = url
        var connection: HttpURLConnection?
        var response: ResponseInfo?

        while (true) {
            val conn = openConnection(currentUri)
            var keep = false
            try {
                headers.forEach { (name, value) -> conn.setRequestProperty(name, value) }
                val code = conn.responseCode
                response = ResponseInfo.of(code, conn.url, conn)

                if (code in 300..308 && code != HttpURLConnection.HTTP_NOT_MODIFIED && code != 306) {
                    val seen = redirects ?: mutableListOf<URL>().also { redirects = it }
                    if (seen.size >= MAX_REDIRECTS) throw IOException("Too much redirects")

                    val location = conn.getHeaderField("Location")
                    if (location.isNullOrBlank()) throw IOException("Redirected to an empty location")

                    val target = currentUri.toURI().resolve(location).toURL()
                    seen.add(target)
                    if (!isHttpUri(target)) throw IOException("Redirected to non-HTTP URL: $target")
                    currentUri = target
                } else {
                    keep = true
                    connection = conn
                    break
                }
            } finally {
                if (!keep) disconnectQuietly(conn)
            }
        }

        val code = response.code

        if (resumeRequested && code == 416 /* HTTP_RANGE_NOT_SATISFIABLE */) {
            //已有分段不再可用：丢弃续传上下文，从头下载
            state.resume = null
            state.discardSink()
            return AttemptResult.RESTART_FREE
        }
        if (code / 100 == 4) throw HttpResultException(code, "HTTP $code: $url")
        if (code / 100 != 2) throw HttpResultException(code, "HTTP $code: $url")

        val contentLength = response.headerAsLong("content-length")
        val contentEncoding = ContentEncoding.fromHeaders(response)

        if (state.sink == null) {
            state.sink = FileSink(targetFile, sha1)
            state.resume = ResumeContext.of(response)
        } else if (resumeRequested) {
            if (state.resume!!.canResume(code, response)) {
                Logger.info(TAG, "Resuming $url from ${state.resume!!.countUncompressed}")
            } else {
                //服务器没能按段续传：丢弃已有内容，从头开始
                state.resume = null
                state.discardSink()
                return AttemptResult.RESTART_FREE
            }
        } else {
            state.discardSink()
            state.sink = FileSink(targetFile, sha1)
            state.resume = ResumeContext.of(response)
        }

        var inputStream: InputStream? = null
        var bodyConsumed = false
        try {
            inputStream = connection.inputStream
            transfer(state.sink!!, state.resume, inputStream, contentLength, contentEncoding, abortIfSlow, onBytes)
            inputStream = null
            bodyConsumed = true
        } catch (e: Throwable) {
            if (state.sink?.broken == true) {
                //写盘失败（磁盘错误等）：整个上下文作废，重试从零开始
                state.resume = null
                state.discardSink()
            }
            throw e
        } finally {
            runCatching { inputStream?.close() }
            if (!bodyConsumed) disconnectQuietly(connection)
        }

        try {
            state.sink!!.finish()
        } catch (e: Throwable) {
            state.resume = null
            state.discardSink()
            throw e
        }
        state.resume = null
        state.sink = null

        val elapsed = System.currentTimeMillis() - startTime
        val received = if (contentLength >= 0) contentLength else 0L
        Logger.info(TAG, "[Fetcher] host=${url.host}, code=$code, expected=$contentLength, received=$received, elapsed=${elapsed}ms, attempt=$attemptNumber/$maxAttempts, success")

        return AttemptResult.DONE
    }

    private fun transfer(
        sink: FileSink,
        resume: ResumeContext?,
        rawInput: InputStream,
        contentLength: Long,
        contentEncoding: ContentEncoding,
        abortIfSlow: Boolean,
        onBytes: (Long) -> Unit
    ) {
        val counter = CountingInputStream(rawInput)
        val transferStartMs = System.currentTimeMillis()
        var windowStartMs = transferStartMs
        var windowBytes = 0L
        var slowSinceMs = 0L
        contentEncoding.wrap(counter).use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            var lastDownloaded = 0L
            while (true) {
                if (Thread.currentThread().isInterrupted) throw InterruptedIOException("Cancelled")
                val len = input.read(buffer)
                if (len == -1) break
                sink.write(buffer, 0, len)
                resume?.addBytes(len.toLong())
                val delta = counter.downloaded - lastDownloaded
                onBytes(delta)
                lastDownloaded = counter.downloaded

                if (abortIfSlow) {
                    val now = System.currentTimeMillis()
                    windowBytes += delta
                    val elapsedSinceStart = now - transferStartMs
                    val windowElapsed = now - windowStartMs
                    if (elapsedSinceStart >= SLOW_SOURCE_GRACE_MILLIS && windowElapsed >= 1_000L) {
                        val bps = (windowBytes * 1_000L) / windowElapsed
                        if (bps < SLOW_SOURCE_MIN_BPS) {
                            if (slowSinceMs == 0L) {
                                slowSinceMs = now
                            } else if (now - slowSinceMs >= SLOW_SOURCE_STALL_MILLIS) {
                                throw SlowSourceException("Speed ${bps / 1024} KB/s below threshold for ${SLOW_SOURCE_STALL_MILLIS / 1000}s")
                            }
                        } else {
                            slowSinceMs = 0L
                        }
                        windowStartMs = now
                        windowBytes = 0L
                    }
                }
            }
            if (Thread.currentThread().isInterrupted) throw InterruptedIOException("Cancelled")
            onBytes(counter.downloaded - lastDownloaded)

            if (contentLength >= 0 && counter.downloaded != contentLength) {
                throw IOException("Unexpected file size: ${counter.downloaded}, expected: $contentLength")
            }
        }
    }

    private fun openConnection(url: URL): HttpURLConnection {
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
        connection.readTimeout = READ_TIMEOUT_MILLIS
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", URL_USER_AGENT)
        connection.setRequestProperty("Connection", "keep-alive")
        connection.setRequestProperty("Accept-Encoding", "gzip")
        return connection
    }

    private fun isHttpUri(url: URL): Boolean =
        url.protocol.equals("http", ignoreCase = true) || url.protocol.equals("https", ignoreCase = true)

    private fun disconnectQuietly(connection: HttpURLConnection?) {
        if (connection == null) return
        runCatching { connection.errorStream?.close() }
        connection.disconnect()
    }

    private class CountingInputStream(input: InputStream) : InputStream() {
        private val delegate = input
        var downloaded = 0L
            private set

        override fun read(): Int {
            val value = delegate.read()
            if (value >= 0) downloaded++
            return value
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val count = delegate.read(buffer, offset, length)
            if (count >= 0) downloaded += count
            return count
        }

        override fun close() {
            delegate.close()
        }
    }
}
