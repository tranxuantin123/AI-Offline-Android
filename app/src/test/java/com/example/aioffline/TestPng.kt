package com.example.aioffline

/** A plain PNG (the JDK's image classes are not on the Android test classpath). */
internal fun png(w: Int, h: Int, argb: IntArray): ByteArray {
    val raw = java.io.ByteArrayOutputStream()
    for (y in 0 until h) {
        raw.write(0)
        for (x in 0 until w) { val c = argb[y * w + x]; raw.write(c shr 16 and 0xFF); raw.write(c shr 8 and 0xFF); raw.write(c and 0xFF); raw.write(c ushr 24) }
    }
    val packed = java.io.ByteArrayOutputStream().also { b -> java.util.zip.DeflaterOutputStream(b).use { it.write(raw.toByteArray()) } }.toByteArray()
    val out = java.io.ByteArrayOutputStream()
    val d = java.io.DataOutputStream(out)
    d.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
    fun chunk(type: String, data: ByteArray) {
        val body = type.toByteArray(Charsets.US_ASCII) + data
        d.writeInt(data.size); d.write(body)
        d.writeInt(java.util.zip.CRC32().also { it.update(body) }.value.toInt())
    }
    chunk("IHDR", java.nio.ByteBuffer.allocate(13).putInt(w).putInt(h).put(8).put(6).put(0).put(0).put(0).array())
    chunk("IDAT", packed)
    chunk("IEND", ByteArray(0))
    return out.toByteArray()
}
