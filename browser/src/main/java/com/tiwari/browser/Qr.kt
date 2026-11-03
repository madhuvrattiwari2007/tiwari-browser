package com.tiwari.browser

/** QR code encoder (byte mode, error correction level M, versions 1-20), so a page link can be shown as a code another phone's camera scans. No library, nothing leaves the phone. */
object Qr {
    /** Max bytes that fit (version 20, level M). */
    const val MAX_BYTES = 666

    // per version 1..20, level M: EC codewords per block, blocks in group 1, data codewords per block in group 1, blocks in group 2, data codewords per block in group 2
    private val BLK = arrayOf(
        intArrayOf(10, 1, 16, 0, 0), intArrayOf(16, 1, 28, 0, 0), intArrayOf(26, 1, 44, 0, 0), intArrayOf(18, 2, 32, 0, 0), intArrayOf(24, 2, 43, 0, 0),
        intArrayOf(16, 4, 27, 0, 0), intArrayOf(18, 4, 31, 0, 0), intArrayOf(22, 2, 38, 2, 39), intArrayOf(22, 3, 36, 2, 37), intArrayOf(26, 4, 43, 1, 44),
        intArrayOf(30, 1, 50, 4, 51), intArrayOf(22, 6, 36, 2, 37), intArrayOf(22, 8, 37, 1, 38), intArrayOf(24, 4, 40, 5, 41), intArrayOf(24, 5, 41, 5, 42),
        intArrayOf(28, 7, 45, 3, 46), intArrayOf(28, 10, 46, 1, 47), intArrayOf(26, 9, 43, 4, 44), intArrayOf(26, 3, 44, 11, 45), intArrayOf(26, 3, 41, 13, 42))
    private val ALIGN = arrayOf(intArrayOf(), intArrayOf(6, 18), intArrayOf(6, 22), intArrayOf(6, 26), intArrayOf(6, 30), intArrayOf(6, 34), intArrayOf(6, 22, 38), intArrayOf(6, 24, 42),
        intArrayOf(6, 26, 46), intArrayOf(6, 28, 50), intArrayOf(6, 30, 54), intArrayOf(6, 32, 58), intArrayOf(6, 34, 62), intArrayOf(6, 26, 46, 66), intArrayOf(6, 26, 48, 70),
        intArrayOf(6, 26, 50, 74), intArrayOf(6, 30, 54, 78), intArrayOf(6, 30, 56, 82), intArrayOf(6, 30, 58, 86), intArrayOf(6, 34, 62, 90))

    private fun dataCw(v: Int): Int { val b = BLK[v - 1]; return b[1] * b[2] + b[3] * b[4] }

    private val EXP = IntArray(512); private val LOG = IntArray(256)
    init { var x = 1; for (i in 0 until 255) { EXP[i] = x; LOG[x] = i; x = x shl 1; if (x and 0x100 != 0) x = x xor 0x11D }; for (i in 255 until 512) EXP[i] = EXP[i - 255] }
    private fun mul(a: Int, b: Int) = if (a == 0 || b == 0) 0 else EXP[LOG[a] + LOG[b]]

    private fun rs(data: IntArray, ecLen: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until ecLen) { val ng = IntArray(gen.size + 1); for (j in gen.indices) { ng[j] = ng[j] xor gen[j]; ng[j + 1] = ng[j + 1] xor mul(gen[j], EXP[i]) }; gen = ng }
        val res = IntArray(ecLen)
        for (d in data) { val f = d xor res[0]; for (i in 0 until ecLen - 1) res[i] = res[i + 1] xor mul(gen[i + 1], f); res[ecLen - 1] = mul(gen[ecLen], f) }
        return res
    }

    /** SVG picture of the code with a 4-module quiet zone, as a data address; null when [text] cannot be encoded. Dark modules are drawn as one path of horizontal runs. */
    fun svgDataUri(text: String): String? {
        val m = encode(text) ?: return null; val n = m.size; val z = 4; val sb = StringBuilder()
        for (r in 0 until n) { var c = 0; while (c < n) { if (m[r][c]) { var e = c; while (e < n && m[r][e]) e++; sb.append("M").append(c + z).append(' ').append(r + z).append('h').append(e - c).append("v1h-").append(e - c).append('z'); c = e } else c++ } }
        val sz = n + 2 * z
        val svg = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 $sz $sz' shape-rendering='crispEdges'><rect width='$sz' height='$sz' fill='#fff'/><path d='$sb' fill='#000'/></svg>"
        return "data:image/svg+xml;base64," + android.util.Base64.encodeToString(svg.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
    }

    /** Module matrix (true = dark), size 17 + 4 * version, without the quiet zone. Null when [text] is empty or does not fit. */
    fun encode(text: String): Array<BooleanArray>? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return null
        var ver = 0
        for (v in 1..20) { val need = 4 + (if (v < 10) 8 else 16) + 8 * bytes.size; if (dataCw(v) * 8 >= need) { ver = v; break } }
        if (ver == 0) return null
        val bits = ArrayList<Int>()
        fun put(value: Int, n: Int) { for (i in n - 1 downTo 0) bits.add((value shr i) and 1) }
        put(4, 4); put(bytes.size, if (ver < 10) 8 else 16); for (b in bytes) put(b.toInt() and 0xFF, 8)
        val cap = dataCw(ver) * 8
        var t = 0; while (t < 4 && bits.size < cap) { bits.add(0); t++ }
        while (bits.size % 8 != 0) bits.add(0)
        var pad = 0xEC; while (bits.size < cap) { put(pad, 8); pad = if (pad == 0xEC) 0x11 else 0xEC }
        val cw = IntArray(cap / 8) { i -> var x = 0; for (k in 0 until 8) x = (x shl 1) or bits[i * 8 + k]; x }
        val b = BLK[ver - 1]; val nBlocks = b[1] + b[3]
        val dataBlocks = ArrayList<IntArray>(); val ecBlocks = ArrayList<IntArray>(); var pos = 0
        for (i in 0 until nBlocks) { val len = if (i < b[1]) b[2] else b[4]; val d = cw.copyOfRange(pos, pos + len); pos += len; dataBlocks.add(d); ecBlocks.add(rs(d, b[0])) }
        val inter = ArrayList<Int>()
        for (i in 0 until dataBlocks.maxOf { it.size }) for (d in dataBlocks) if (i < d.size) inter.add(d[i])
        for (i in 0 until b[0]) for (e in ecBlocks) inter.add(e[i])
        val n = 17 + 4 * ver
        val fn = Array(n) { BooleanArray(n) }; val base = Array(n) { BooleanArray(n) }
        fun setF(r: Int, c: Int, dark: Boolean) { if (r in 0 until n && c in 0 until n) { base[r][c] = dark; fn[r][c] = true } }
        fun finder(r0: Int, c0: Int) { for (dr in -1..7) for (dc in -1..7) { val dark = dr in 0..6 && dc in 0..6 && (dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4)); setF(r0 + dr, c0 + dc, dark) } }
        finder(0, 0); finder(0, n - 7); finder(n - 7, 0)
        for (i in 8 until n - 8) { setF(6, i, i % 2 == 0); setF(i, 6, i % 2 == 0) }
        val ap = ALIGN[ver - 1]
        for (r in ap) for (c in ap) { if ((r == 6 && c == 6) || (r == 6 && c == ap.last()) || (r == ap.last() && c == 6)) continue
            for (dr in -2..2) for (dc in -2..2) setF(r + dr, c + dc, maxOf(Math.abs(dr), Math.abs(dc)) != 1) }
        setF(n - 8, 8, true)
        for (i in 0..8) { if (i != 6) { fn[8][i] = true; fn[i][8] = true } }
        for (i in 0 until 8) { fn[8][n - 1 - i] = true; fn[n - 1 - i][8] = true }
        if (ver >= 7) for (i in 0 until 6) for (j in 0 until 3) { fn[i][n - 11 + j] = true; fn[n - 11 + j][i] = true }
        // data placement
        val dataM = Array(n) { BooleanArray(n) }
        var bi = 0; var up = true; var col = n - 1
        while (col > 0) {
            if (col == 6) col--
            for (k in 0 until n) { val r = if (up) n - 1 - k else k
                for (dc in 0..1) { val c = col - dc; if (!fn[r][c]) { val bit = if (bi < inter.size * 8) (inter[bi / 8] shr (7 - bi % 8)) and 1 == 1 else false; dataM[r][c] = bit; bi++ } } }
            up = !up; col -= 2
        }
        fun maskBit(m: Int, r: Int, c: Int) = when (m) { 0 -> (r + c) % 2 == 0; 1 -> r % 2 == 0; 2 -> c % 3 == 0; 3 -> (r + c) % 3 == 0; 4 -> (r / 2 + c / 3) % 2 == 0
            5 -> (r * c) % 2 + (r * c) % 3 == 0; 6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0; else -> ((r + c) % 2 + (r * c) % 3) % 2 == 0 }
        fun build(m: Int): Array<BooleanArray> {
            val g = Array(n) { r -> BooleanArray(n) { c -> if (fn[r][c]) base[r][c] else dataM[r][c] xor maskBit(m, r, c) } }
            var f = ((0 shl 3) or m) shl 10; var rem = f
            for (i in 14 downTo 10) if ((rem shr i) and 1 == 1) rem = rem xor (0x537 shl (i - 10))
            val fmt = (((0 shl 3) or m) shl 10 or rem) xor 0x5412
            fun fb(i: Int) = (fmt shr i) and 1 == 1
            for (i in 0..5) g[i][8] = fb(i); g[7][8] = fb(6); g[8][8] = fb(7); g[8][7] = fb(8); for (i in 9..14) g[8][14 - i] = fb(i)
            for (i in 0..7) g[8][n - 1 - i] = fb(i); for (i in 8..14) g[n - 15 + i][8] = fb(i)
            g[n - 8][8] = true
            if (ver >= 7) { var r2 = ver shl 12; for (i in 17 downTo 12) if ((r2 shr i) and 1 == 1) r2 = r2 xor (0x1F25 shl (i - 12))
                val vi = (ver shl 12) or r2
                for (i in 0 until 18) { val bit = (vi shr i) and 1 == 1; g[i / 3][n - 11 + i % 3] = bit; g[n - 11 + i % 3][i / 3] = bit } }
            return g
        }
        fun penalty(g: Array<BooleanArray>): Int {
            var p = 0
            for (r in 0 until n) { var run = 1; for (c in 1 until n) { if (g[r][c] == g[r][c - 1]) { run++; if (run == 5) p += 3 else if (run > 5) p++ } else run = 1 } }
            for (c in 0 until n) { var run = 1; for (r in 1 until n) { if (g[r][c] == g[r - 1][c]) { run++; if (run == 5) p += 3 else if (run > 5) p++ } else run = 1 } }
            for (r in 0 until n - 1) for (c in 0 until n - 1) if (g[r][c] == g[r][c + 1] && g[r][c] == g[r + 1][c] && g[r][c] == g[r + 1][c + 1]) p += 3
            var dark = 0; for (r in 0 until n) for (c in 0 until n) if (g[r][c]) dark++
            p += (Math.abs(dark * 100 / (n * n) - 50) / 5) * 10
            return p
        }
        var best = build(0); var bp = penalty(best)
        for (m in 1..7) { val g = build(m); val pp = penalty(g); if (pp < bp) { best = g; bp = pp } }
        return best
    }

    /** Black-on-white bitmap with a 4-module quiet zone, each module [scale] pixels. Null when [text] does not fit. */
    fun bitmap(text: String, scale: Int): android.graphics.Bitmap? {
        val m = encode(text) ?: return null
        val q = 4; val n = m.size + 2 * q; val px = IntArray(n * scale * n * scale) { 0xFFFFFFFF.toInt() }
        for (r in m.indices) for (c in m.indices) if (m[r][c]) for (dy in 0 until scale) for (dx in 0 until scale) px[((r + q) * scale + dy) * n * scale + (c + q) * scale + dx] = 0xFF000000.toInt()
        return android.graphics.Bitmap.createBitmap(px, n * scale, n * scale, android.graphics.Bitmap.Config.ARGB_8888)
    }
}
