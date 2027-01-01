package com.movtery.zalithlauncher.crashlogs

import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets

/**
 * Memory-safe streaming crash log reader inspired by Fold Craft Launcher's CrashLogSource.
 *
 * Scans the log file in 64KB chunks on a background thread to build a compact line-offset index,
 * splits excessively long lines on UTF-8 boundaries (~1024 bytes), and serves lines on demand
 * through a `FileChannel.map` (falling back to `FileChannel.read`) backed by a 256-entry LRU cache.
 */
class CrashLogSource private constructor(
    private val raf: RandomAccessFile,
    private val channel: FileChannel,
    private val mapped: MappedByteBuffer?,
    private val offsets: LongArray,
    private val lengths: IntArray,
    val fileSize: Long
) : Closeable {

    val lineCount: Int get() = offsets.size

    private val lruCache = object : LinkedHashMap<Int, String>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, String>?): Boolean {
            return size > 256
        }
    }

    @Synchronized
    fun readLine(index: Int): String {
        if (index < 0 || index >= offsets.size) return ""
        lruCache[index]?.let { return it }

        val offset = offsets[index]
        val length = lengths[index]
        if (length <= 0) return ""

        val bytes = ByteArray(length)
        if (mapped != null && offset + length <= mapped.capacity()) {
            val dup = mapped.duplicate()
            dup.position(offset.toInt())
            dup.get(bytes, 0, length)
        } else {
            val buf = ByteBuffer.wrap(bytes)
            var read = 0
            while (read < length) {
                val n = channel.read(buf, offset + read)
                if (n <= 0) break
                read += n
            }
        }
        var end = bytes.size
        while (end > 0 && (bytes[end - 1] == '\n'.code.toByte() || bytes[end - 1] == '\r'.code.toByte())) {
            end--
        }
        val text = String(bytes, 0, end, StandardCharsets.UTF_8)
        lruCache[index] = text
        return text
    }

    @Synchronized
    override fun close() {
        lruCache.clear()
        runCatching { channel.close() }
        runCatching { raf.close() }
    }

    companion object {
        private const val SCAN_BUFFER_SIZE = 64 * 1024
        private const val MAX_SEGMENT_BYTES = 1024
        private const val MAX_MMAP_SIZE = 2L * 1024L * 1024L * 1024L - 1L

        fun open(file: File): CrashLogSource {
            val raf = RandomAccessFile(file, "r")
            val channel = raf.channel
            val size = channel.size()

            val offsetsList = LongArrayBuilder()
            val lengthsList = IntArrayBuilder()

            val scanBuf = ByteArray(SCAN_BUFFER_SIZE)
            var pos = 0L
            var segStart = 0L
            var segLen = 0

            while (pos < size) {
                val toRead = minOf(SCAN_BUFFER_SIZE.toLong(), size - pos).toInt()
                val n = raf.read(scanBuf, 0, toRead)
                if (n <= 0) break

                for (i in 0 until n) {
                    val b = scanBuf[i]
                    val absPos = pos + i
                    if (b == '\n'.code.toByte()) {
                        offsetsList.add(segStart)
                        lengthsList.add(segLen)
                        segStart = absPos + 1
                        segLen = 0
                    } else {
                        segLen++
                        if (segLen >= MAX_SEGMENT_BYTES) {
                            // Avoid splitting mid-UTF-8 multibyte sequence when possible
                            val nextByte = if (i + 1 < n) scanBuf[i + 1].toInt() and 0xFF else 0
                            val isContinuation = (nextByte and 0xC0) == 0x80
                            if (!isContinuation || segLen >= MAX_SEGMENT_BYTES + 4) {
                                offsetsList.add(segStart)
                                lengthsList.add(segLen)
                                segStart = absPos + 1
                                segLen = 0
                            }
                        }
                    }
                }
                pos += n
            }

            if (segLen > 0 || offsetsList.size == 0) {
                offsetsList.add(segStart)
                lengthsList.add(segLen)
            }

            val mapped = if (size in 1..MAX_MMAP_SIZE) {
                runCatching { channel.map(FileChannel.MapMode.READ_ONLY, 0, size) }.getOrNull()
            } else null

            return CrashLogSource(
                raf = raf,
                channel = channel,
                mapped = mapped,
                offsets = offsetsList.toArray(),
                lengths = lengthsList.toArray(),
                fileSize = size
            )
        }
    }
}

private class LongArrayBuilder(initialCapacity: Int = 256) {
    private var data = LongArray(initialCapacity)
    var size = 0
        private set

    fun add(value: Long) {
        if (size == data.size) {
            data = data.copyOf(data.size * 2)
        }
        data[size++] = value
    }

    fun toArray(): LongArray = data.copyOf(size)
}

private class IntArrayBuilder(initialCapacity: Int = 256) {
    private var data = IntArray(initialCapacity)
    var size = 0
        private set

    fun add(value: Int) {
        if (size == data.size) {
            data = data.copyOf(data.size * 2)
        }
        data[size++] = value
    }

    fun toArray(): IntArray = data.copyOf(size)
}
