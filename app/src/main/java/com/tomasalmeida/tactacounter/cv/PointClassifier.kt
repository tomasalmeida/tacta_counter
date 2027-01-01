package com.tomasalmeida.tactacounter.cv

import com.tomasalmeida.tactacounter.model.TactaColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class DetectedPoint(val x: Float, val y: Float, val radius: Float, val color: TactaColor)
data class DetectionResult(val width: Int, val height: Int, val typicalRadius: Float, val points: List<DetectedPoint>, val colors: List<TactaColor>)

internal data class RingStats(val colored: Double, val uniform: Double, val rgb: IntArray, val hue: Double, val chroma: Double, val value: Double, val bgDist: Double)
internal data class ColorContext(val bg: IntArray, val white: Double)
internal data class Candidate(val blob: BrightBlob, val ring: RingStats, var region: Double = 0.0, var extent: Double = 0.0, var accepted: Boolean = false)

private const val MIN_CHROMA = 14
private const val MIN_BG_DIST = 32.0
private const val MIN_PEAK = .5
private const val MIN_CONTRAST = 65.0

fun detectPoints(source: RgbaImage): DetectionResult {
    val image = whiteBalance(limitSize(source, 2400)); val p = computePlanes(image)
    val scale = max(image.width, image.height) / 1600.0
    val maxArea = (600 * scale * scale).roundToInt().coerceAtLeast(1)
    val blobs = findBrightBlobs(p, BlobParams((10 * scale).roundToInt(), 25f, 100f, maxArea))
    val compact = blobs.filter { it.area >= 3 && it.elongation <= 1.8f && it.fill >= .5f }
    val roughPeak = percentile(compact.map { it.peak.toDouble() }, .9).takeIf { it > 0 } ?: 200.0
    val ctx = ColorContext(estimateBackground(p, blobs.filter { it.peak >= .6 * roughPeak }, .65 * roughPeak), .8 * roughPeak)
    val sizes = mutableListOf<Double>(); val peaks = mutableListOf<Double>()
    for (b in compact) if (b.peak >= .6 * roughPeak) {
        val (r0, r1) = ringRadii(b.radius.toDouble()); val ring = ringStats(p, ringPixels(p, b.x.toDouble(), b.y.toDouble(), r0, r1), ctx)
        if (ring.colored > .7 && ring.uniform > .7 && b.peak - ring.rgb.minOrNull()!! >= MIN_CONTRAST) { sizes += b.radius.toDouble(); peaks += b.peak.toDouble() }
    }
    val dotRadius = median(sizes).takeIf { it > 0 } ?: 2 * scale
    val dotPeak = median(peaks).takeIf { it > 0 } ?: 200.0
    val strict = findBrightBlobs(p, BlobParams((10 * scale).roundToInt(), 50f, (.8 * dotPeak).roundToInt().toFloat(), maxArea))
    val dotArea = PI * dotRadius * dotRadius; val (r0, r1) = ringRadii(dotRadius)
    val cap = (400 * dotArea).roundToInt().coerceAtLeast(1)
    val meter = RegionMeter(p, cap)
    val candidates = mutableListOf<Candidate>()
    for (b in blobs + strict) {
        if (b.area < 2 || b.radius > dotRadius * 2.5) continue
        val ringPixels = ringPixels(p, b.x.toDouble(), b.y.toDouble(), r0, r1)
        val ring = ringStats(p, ringPixels, ctx); val c = Candidate(b, ring); candidates += c
        if (b.radius < dotRadius * .55 || b.radius > dotRadius * 1.7 || b.elongation > 1.9f || b.fill < .45f || ring.colored < .4) continue
        if (b.peak < MIN_PEAK * dotPeak || b.peak - ring.rgb.minOrNull()!! < MIN_CONTRAST) continue
        val dull = ring.bgDist < 60 || ring.chroma < 75
        if (ring.uniform < if (dull) .85 else .4) continue
        val measured = meter.measure(b.x.toDouble(), b.y.toDouble(), ringPixels, ring.rgb, cap)
        c.region = measured.first / dotArea; c.extent = measured.second / dotRadius
        if (c.region >= 4 && c.extent >= 4 && !((ring.bgDist < 60 || ring.chroma < 45) && c.region >= 200)) c.accepted = true
    }
    val accepted = candidates.filter { it.accepted }.sortedByDescending { it.blob.fill / it.blob.elongation }
    val kept = mutableListOf<Candidate>()
    for (c in accepted) if (kept.none { hypot((it.blob.x - c.blob.x).toDouble(), (it.blob.y - c.blob.y).toDouble()) < 2 * dotRadius }) kept += c
    val named = assignColors(kept)
    val points = kept.mapIndexedNotNull { i, c -> named.getOrNull(i)?.let { DetectedPoint(c.blob.x, c.blob.y, c.blob.radius, it) } }
    val colors = TactaColor.entries.filter { color -> points.any { it.color == color } }
    return DetectionResult(image.width, image.height, dotRadius.toFloat(), points, colors)
}

private fun percentile(xs: List<Double>, q: Double): Double = xs.sorted().getOrNull((xs.size * q).toInt().coerceAtMost(xs.size - 1)) ?: 0.0
private fun median(xs: List<Double>) = percentile(xs, .5)
private fun ringRadii(r: Double) = (r + max(1.0, .35 * r)) to (r + max(2.0, .9 * r))
private fun hypot(x: Double, y: Double) = kotlin.math.sqrt(x * x + y * y)

private fun ringPixels(p: Planes, cx: Double, cy: Double, r0: Double, r1: Double): IntArray {
    val out = ArrayList<Int>(); val steps = max(2, (r1 - r0).roundToInt() + 1)
    for (k in 0 until steps) { val rho = r0 + (r1 - r0) * k / (steps - 1); val n = max(16, (2 * PI * rho).roundToInt())
        for (a in 0 until n) { val t = 2 * PI * (a + .5 * k) / n; val x = (cx + rho * cos(t) - .5).roundToInt(); val y = (cy + rho * sin(t) - .5).roundToInt(); if (x in 0 until p.width && y in 0 until p.height) out += y * p.width + x }
    }; return out.toIntArray()
}

private fun rgbDist(p: Planes, i: Int, rgb: IntArray): Int { val o = i * 4; return maxOf(abs(p.rgba.pixels[o].unsigned() - rgb[0]), abs(p.rgba.pixels[o + 1].unsigned() - rgb[1]), abs(p.rgba.pixels[o + 2].unsigned() - rgb[2])) }
private fun estimateBackground(p: Planes, blobs: List<BrightBlob>, maxValue: Double): IntArray {
    val hist = IntArray(4096); val sums = Array(4096) { IntArray(3) }
    for (b in blobs) if (b.area >= 3) for (i in ringPixels(p, b.x.toDouble(), b.y.toDouble(), b.radius + 1.0, b.radius + 3.0)) {
        val v = p.value[i].unsigned(); val ch = p.chroma[i].unsigned(); if (v >= maxValue || v < 15 || ch > 80) continue
        val o = i * 4; val r = p.rgba.pixels[o].unsigned(); val g = p.rgba.pixels[o+1].unsigned(); val bl = p.rgba.pixels[o+2].unsigned(); val k = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (bl shr 4)
        hist[k]++; sums[k][0] += r; sums[k][1] += g; sums[k][2] += bl
    }
    var best = 0; var bestK = 0
    for (k in 0..4095) { if (hist[k] == 0) continue; val r = k shr 8; val g = (k shr 4) and 15; val b = k and 15; var s=0
        for (dr in -1..1) for (dg in -1..1) for (db in -1..1) { val rr=r+dr; val gg=g+dg; val bb=b+db; if (rr in 0..15 && gg in 0..15 && bb in 0..15) s += hist[(rr shl 8) or (gg shl 4) or bb] }
        if (s > best) { best=s; bestK=k }
    }; val n = hist[bestK].coerceAtLeast(1); return IntArray(3) { sums[bestK][it] / n }
}

private fun ringStats(p: Planes, ring: IntArray, ctx: ColorContext): RingStats {
    val samples = ring.filter { i -> p.chroma[i].unsigned() >= MIN_CHROMA && p.chroma[i].unsigned() >= .08 * p.value[i].unsigned() && p.white[i].unsigned() < ctx.white && rgbDist(p, i, ctx.bg) >= MIN_BG_DIST }
    if (samples.isEmpty()) return RingStats(0.0,0.0,intArrayOf(0,0,0),0.0,0.0,0.0,0.0)
    fun med(channel: Int) = samples.map { p.rgba.pixels[it*4+channel].unsigned() }.sorted().let { it[it.size/2] }
    val rgb = intArrayOf(med(0),med(1),med(2)); val tol=max(30.0,.22*rgb.maxOrNull()!!); val near=ring.count { i -> (0..2).all { abs(p.rgba.pixels[i*4+it].unsigned()-rgb[it]) <= tol } }
    val hsv=rgbToHsv(rgb[0].toDouble(),rgb[1].toDouble(),rgb[2].toDouble()); val bg=rgb.indices.maxOf { abs(rgb[it]-ctx.bg[it]).toDouble() }
    return RingStats(samples.size.toDouble()/ring.size.coerceAtLeast(1), near.toDouble()/ring.size.coerceAtLeast(1), rgb, hsv.first, hsv.third-rgb.minOrNull()!!, hsv.third, bg)
}
private fun rgbToHsv(r: Double,g: Double,b: Double): Triple<Double,Double,Double> { val mx=maxOf(r,g,b); val mn=minOf(r,g,b); val d=mx-mn; var h=when { d==0.0 -> 0.0; mx==r -> ((g-b)/d)%6; mx==g -> (b-r)/d+2; else -> (r-g)/d+4 }*60; if(h<0)h+=360; return Triple(h,if(mx==0.0)0.0 else d/mx,mx) }

internal class RegionMeter(private val p: Planes, maxQueueSize: Int) {
    private val seen=IntArray(p.width*p.height); private var id=0
    private val queue=IntArray(minOf(p.width*p.height, maxQueueSize.coerceAtLeast(1)))
    internal val queueCapacity: Int get() = queue.size
    fun measure(cx: Double,cy: Double,ring:IntArray,rgb:IntArray,cap:Int):Pair<Double,Double>{ id++; val tol=max(30.0,.22*rgb.maxOrNull()!!); var head=0;var tail=0
        fun ok(i:Int):Boolean=i in seen.indices && seen[i]!=id && (0..2).all { abs(p.rgba.pixels[i*4+it].unsigned()-rgb[it])<=tol }
        val limit=minOf(cap, queue.size)
        for(i in ring) if(tail < limit && ok(i)){seen[i]=id;queue[tail++]=i}; var far=0.0
        while(head<tail&&tail<limit){
            val i=queue[head++];val x=i%p.width;val y=i/p.width
            far=max(far,(x+.5-cx)*(x+.5-cx)+(y+.5-cy)*(y+.5-cy))
            if(x>0&&tail<limit&&ok(i-1)){seen[i-1]=id;queue[tail++]=i-1}
            if(x<p.width-1&&tail<limit&&ok(i+1)){seen[i+1]=id;queue[tail++]=i+1}
            if(y>0&&tail<limit&&ok(i-p.width)){seen[i-p.width]=id;queue[tail++]=i-p.width}
            if(y<p.height-1&&tail<limit&&ok(i+p.width)){seen[i+p.width]=id;queue[tail++]=i+p.width}
        }
        return tail.toDouble() to sqrt(far)
    }
}
