package com.example.aioffline

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * A05.47: what a GGUF file is ("general.architecture": qwen35, gemma4, clip…), read from the first bytes of the file,
 * so the Cài đặt can say which model is in each slot and a wrong file is refused before it is copied.
 * Only the head of the file is read (the key is near the start); null when it is not there or the file is not GGUF.
 */
internal object GgufInfo {
    /** How much of a file is read to find the key. */
    const val HEAD = 1 shl 20
    private const val ARCH = "general.architecture"

    fun architecture(file: File): String? = runCatching {
        file.inputStream().use { input ->
            val head = ByteArray(minOf(HEAD.toLong(), file.length()).toInt())
            var n = 0
            while (n < head.size) {
                val r = input.read(head, n, head.size - n)
                if (r < 0) break
                n += r
            }
            architecture(head, n)
        }
    }.getOrNull()

    /** The architecture in the first [length] bytes of a GGUF file. */
    fun architecture(head: ByteArray, length: Int = head.size): String? = runCatching {
        val b = ByteBuffer.wrap(head, 0, length).order(ByteOrder.LITTLE_ENDIAN)
        if (b.int != 0x46554747) return null   // "GGUF"
        val version = b.int
        if (version < 2) return null
        b.long   // tensors
        val keys = b.long
        if (keys !in 1..100_000) return null
        repeat(minOf(keys, 64L).toInt()) {
            val key = text(b) ?: return null
            val type = b.int
            if (key == ARCH) return if (type == STRING) text(b)?.takeIf { it.isNotBlank() && it.length <= 64 } else null
            if (!skip(b, type)) return null
        }
        null
    }.getOrNull()

    private const val STRING = 8
    private const val ARRAY = 9

    private fun text(b: ByteBuffer): String? {
        val size = b.long
        if (size < 0 || size > b.remaining()) return null
        val bytes = ByteArray(size.toInt())
        b.get(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    /** Bytes of one value of [type]; -1 for a string (its own length) or an unknown type. */
    private fun width(type: Int): Int = when (type) {
        0, 1, 7 -> 1
        2, 3 -> 2
        4, 5, 6 -> 4
        10, 11, 12 -> 8
        else -> -1
    }

    /** Steps over one value; false when it cannot (an unknown type, or more than the head holds). */
    private fun skip(b: ByteBuffer, type: Int): Boolean {
        width(type).takeIf { it > 0 }?.let { if (it > b.remaining()) return false; b.position(b.position() + it); return true }
        return when (type) {
            STRING -> text(b) != null
            ARRAY -> {
                val inner = b.int
                val count = b.long
                if (count < 0 || count > b.remaining()) return false
                val w = width(inner)
                when {
                    w > 0 -> if (count * w > b.remaining()) false else { b.position(b.position() + (count * w).toInt()); true }
                    inner == STRING -> (0 until count).all { text(b) != null }
                    else -> false
                }
            }
            else -> false
        }
    }
}
