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

    /**
     * A05.56 (Tín 07:48: "python" → Android closed the app, signal 9, before the AI wrote anything): what a model costs in
     * memory is the weights it reads for every token, not its file size. [total]: all the weights; [rowOnly]: tables of
     * which a token reads one row (Gemma 4's per-layer embeddings, 1.8 GB of its 5 GB; the input embeddings when the
     * model has a separate output matrix).
     */
    data class Weights(val total: Long, val rowOnly: Long) {
        val touched: Long get() = total - rowOnly
    }

    /** The weights of a GGUF file, from its tensor table (the head of the file, a few MB); null when it cannot be read. */
    fun weights(file: File): Weights? = runCatching {
        val length = file.length()
        Reader(file.inputStream().buffered(1 shl 16)).use { r -> weights(r, length) }
    }.getOrNull()

    private fun weights(r: Reader, length: Long): Weights? {
        if (r.u32() != 0x46554747) return null   // "GGUF"
        if (r.u32() < 2) return null
        val tensors = r.u64()
        val keys = r.u64()
        if (tensors !in 1..100_000 || keys !in 0..100_000) return null
        var alignment = 32L
        repeat(keys.toInt()) {
            val key = r.text(4096) ?: return null
            val type = r.u32()
            if (key == "general.alignment" && type == 4) alignment = r.u32().toLong() and 0xffffffffL
            else if (!r.skip(type)) return null
        }
        if (alignment !in 1..(1L shl 20)) return null
        val names = ArrayList<String>(tensors.toInt())
        val offsets = LongArray(tensors.toInt())
        for (i in 0 until tensors.toInt()) {
            names += r.text(4096) ?: return null
            val dims = r.u32()
            if (dims !in 1..8) return null
            r.skipBytes(8L * dims)
            r.u32()   // type
            offsets[i] = r.u64()
        }
        val data = length - (r.position + alignment - 1) / alignment * alignment
        // Each tensor runs to the next one (its padding included); the last one to the end of the file.
        val order = offsets.indices.sortedBy { offsets[it] }
        val size = LongArray(offsets.size)
        order.forEachIndexed { k, i -> size[i] = (if (k + 1 < order.size) offsets[order[k + 1]] else data) - offsets[i] }
        if (data <= 0 || size.any { it < 0 }) return null
        fun bytes(name: String) = names.indexOf(name).takeIf { it >= 0 }?.let { size[it] } ?: 0L
        val rowOnly = bytes("per_layer_token_embd.weight") + if ("output.weight" in names) bytes("token_embd.weight") else 0L
        return Weights(data, rowOnly)
    }

    /** Little-endian reads from a stream, counting the bytes read. */
    private class Reader(private val input: java.io.InputStream) : java.io.Closeable {
        var position = 0L
            private set
        private val word = ByteArray(8)

        override fun close() = input.close()

        private fun fill(into: ByteArray, n: Int) {
            var got = 0
            while (got < n) {
                val r = input.read(into, got, n - got)
                if (r < 0) throw java.io.EOFException()
                got += r
            }
            position += n
        }

        fun u32(): Int {
            fill(word, 4)
            return (word[0].toInt() and 0xff) or ((word[1].toInt() and 0xff) shl 8) or
                ((word[2].toInt() and 0xff) shl 16) or ((word[3].toInt() and 0xff) shl 24)
        }

        fun u64(): Long {
            fill(word, 8)
            var v = 0L
            for (i in 7 downTo 0) v = (v shl 8) or (word[i].toLong() and 0xff)
            return v
        }

        fun skipBytes(count: Long) {
            require(count >= 0)
            var left = count
            while (left > 0) {
                val n = input.skip(left)
                if (n > 0) left -= n
                else { if (input.read() < 0) throw java.io.EOFException(); left-- }
            }
            position += count
        }

        /** A string of at most [max] bytes; null when longer. */
        fun text(max: Int): String? {
            val size = u64()
            if (size < 0 || size > max) return null
            val bytes = ByteArray(size.toInt())
            fill(bytes, bytes.size)
            return String(bytes, Charsets.UTF_8)
        }

        /** Steps over one value of [type]; false for a type it does not know. */
        fun skip(type: Int): Boolean {
            width(type).takeIf { it > 0 }?.let { skipBytes(it.toLong()); return true }
            return when (type) {
                STRING -> { val size = u64(); if (size < 0) false else { skipBytes(size); true } }
                ARRAY -> {
                    val inner = u32()
                    val count = u64()
                    val w = width(inner)
                    when {
                        count < 0 -> false
                        w > 0 -> { skipBytes(count * w); true }
                        inner == STRING -> { for (i in 0 until count) { val size = u64(); if (size < 0) return false; skipBytes(size) }; true }
                        else -> false
                    }
                }
                else -> false
            }
        }
    }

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
