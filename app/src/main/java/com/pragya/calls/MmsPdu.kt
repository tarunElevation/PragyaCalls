package com.pragya.calls

class MmsPart(val type: String, val data: ByteArray, val charset: Int)
class MmsMsg(val from: String, val to: List<String>, val date: Long, val subject: String, val parts: List<MmsPart>)

object MmsPdu {
    fun contentLocation(pdu: ByteArray): String? {
        val s = String(pdu, Charsets.ISO_8859_1)
        val i = s.indexOf("http")
        if (i < 0) return null
        val e = s.indexOf('\u0000', i)
        return if (e > i) s.substring(i, e) else s.substring(i)
    }

    fun text(p: MmsPart): String = when (p.charset) {
        1000, 1015 -> String(p.data, Charsets.UTF_16)
        4 -> String(p.data, Charsets.ISO_8859_1)
        else -> String(p.data, Charsets.UTF_8)
    }.trimEnd('\u0000')

    private class R(val b: ByteArray) {
        var p = 0
        fun has() = p < b.size
        fun u8() = b[p++].toInt() and 0xFF
        fun peek() = b[p].toInt() and 0xFF
        fun uintvar(): Int { var v = 0; while (true) { val x = u8(); v = (v shl 7) or (x and 0x7F); if (x and 0x80 == 0) return v } }
        fun cstr(): String {
            if (p < b.size && b[p] == 0x7F.toByte()) p++
            val st = p
            while (p < b.size && b[p] != 0.toByte()) p++
            val r = String(b, st, p - st, Charsets.UTF_8)
            if (p < b.size) p++
            return r
        }
        fun valueLen(): Int { val x = u8(); return if (x == 31) uintvar() else x }
        fun skipValue() {
            val x = peek()
            when {
                x >= 0x80 -> p++
                x <= 30 -> { p++; p += x }
                x == 31 -> { p++; p += uintvar() }
                else -> cstr()
            }
        }
        fun longInt(): Long { val n = u8(); var v = 0L; repeat(n) { v = (v shl 8) or u8().toLong() }; return v }
        fun intValue(): Long = if (peek() >= 0x80) (u8() and 0x7F).toLong() else longInt()
        fun encodedString(): String {
            if (peek() < 32) {
                val len = valueLen(); val end = p + len
                if (peek() >= 0x80) p++ else { val n = u8(); p += n }
                val s = String(b, p, (end - p).coerceAtLeast(0), Charsets.UTF_8).trimEnd('\u0000')
                p = end
                return s
            }
            return cstr()
        }
    }

    private val WK = mapOf(0x03 to "text/plain", 0x1D to "image/gif", 0x1E to "image/jpeg",
        0x20 to "image/png", 0x21 to "image/vnd.wap.wbmp",
        0x23 to "application/vnd.wap.multipart.mixed", 0x33 to "application/vnd.wap.multipart.related")

    private fun ctype(r: R): Pair<String, Int> {
        val x = r.peek()
        if (x >= 0x80) { r.p++; return (WK[x and 0x7F] ?: "application/octet-stream") to 106 }
        if (x >= 32) return r.cstr() to 106
        val len = r.valueLen(); val stop = r.p + len
        val mime = if (r.peek() >= 0x80) (WK[r.u8() and 0x7F] ?: "application/octet-stream") else r.cstr()
        var cs = 106
        while (r.p < stop) {
            val k = r.u8()
            if (k == 0x81) cs = r.intValue().toInt()
            else if (k >= 0x80) r.skipValue()
            else { r.p--; r.cstr(); if (r.p < stop) r.skipValue() }
        }
        r.p = stop
        return mime to cs
    }

    private fun addr(s: String) = s.substringBefore("/TYPE").trim()

    private fun body(r: R): List<MmsPart> {
        val out = ArrayList<MmsPart>()
        val n = r.uintvar()
        repeat(n) {
            val hl = r.uintvar(); val dl = r.uintvar()
            val hs = r.p
            val (mime, cs) = ctype(r)
            r.p = hs + hl
            out.add(MmsPart(mime, r.b.copyOfRange(r.p, r.p + dl), cs))
            r.p += dl
        }
        return out
    }

    fun parse(pdu: ByteArray): MmsMsg? = try {
        val r = R(pdu)
        var from = ""; val to = ArrayList<String>(); var date = System.currentTimeMillis() / 1000; var subject = ""
        var parts: List<MmsPart> = emptyList()
        loop@ while (r.has()) {
            val h = r.u8()
            when (h) {
                0x89 -> { val len = r.valueLen(); val end = r.p + len; if (r.u8() == 0x80) from = addr(r.encodedString()); r.p = end }
                0x97, 0x82 -> to.add(addr(r.encodedString()))
                0x85 -> date = r.longInt()
                0x96 -> subject = r.encodedString()
                0x84 -> { ctype(r); parts = body(r); break@loop }
                else -> if (h >= 0x80) r.skipValue() else break@loop
            }
        }
        MmsMsg(from, to, date * 1000, subject, parts)
    } catch (_: Exception) { null }
}
