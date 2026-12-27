package app.nanquim.engine

import java.io.OutputStream
import java.util.zip.*

/**
 * GZIP comum, comprimido em pedaços ao mesmo tempo por todos os núcleos. O resultado é um arquivo só, que qualquer leitor de GZIP abre,
 * inclusive as versões antigas do app.
 */
class FastGzip(private val out: OutputStream, private val level: Int = 4) : OutputStream() {
    private val size = 1 shl 19; private val parts = Array(Par.n * 2) { ByteArray(size) }; private val lens = IntArray(parts.size); private val packed = arrayOfNulls<ByteArray>(parts.size); private val packedN = IntArray(parts.size)
    private var k = 0; private val crc = CRC32(); private var total = 0L; private var done = false
    init { out.write(byteArrayOf(0x1f, 0x8b.toByte(), 8, 0, 0, 0, 0, 0, 0, 0)) }
    override fun write(b: Int) { write(byteArrayOf(b.toByte()), 0, 1) }
    override fun write(b: ByteArray, off: Int, len: Int) { crc.update(b, off, len); total += len; var o = off; var n = len
        while (n > 0) { val m = minOf(n, size - lens[k]); System.arraycopy(b, o, parts[k], lens[k], m); lens[k] += m; o += m; n -= m; if (lens[k] == size && ++k == parts.size) spill() } }
    private fun spill() { val n = minOf(parts.size, k + 1).let { if (it > k && (k >= parts.size || lens[k] == 0)) k else it }
        Par.each(n) { i -> val z = Deflater(level, true); try { z.setInput(parts[i], 0, lens[i]); var r = packed[i] ?: ByteArray(size + size / 8 + 64).also { packed[i] = it }; var p = 0
            while (true) { val g = z.deflate(r, p, r.size - p, Deflater.SYNC_FLUSH); p += g; if (p < r.size) break; r = r.copyOf(r.size * 2); packed[i] = r }; packedN[i] = p } finally { z.end() } }
        for (i in 0 until n) { out.write(packed[i]!!, 0, packedN[i]); lens[i] = 0 }; k = 0 }
    override fun close() { if (done) return; done = true; spill(); out.write(byteArrayOf(3, 0)); val c = crc.value; for (v in longArrayOf(c, total)) for (s in 0..3) out.write((v shr (8 * s)).toInt() and 255); out.flush(); out.close() }
}
