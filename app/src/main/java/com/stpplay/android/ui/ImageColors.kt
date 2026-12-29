package com.stpplay.android.ui

import android.graphics.Bitmap
import android.graphics.Color as AColor
import coil.size.Size
import coil.transform.Transformation
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

/**
 * Cores tiradas das imagens (a mesma lógica do web player, src/lib/imageColor.ts).
 * - [LogoCrop]: muitos logos de canal chegam num quadrado transparente com o logo pequeno ao meio.
 *   Recorta ao conteúdo e, se o logo tem uma caixa de cor (ex.: branca), guarda essa cor para o
 *   mosaico inteiro ficar dessa cor e o logo não parecer um autocolante.
 * - [ambientColor]: matiz dominante de uma imagem de destaque, para o brilho ambiente.
 */
object LogoTiles {
    /** url -> cor ARGB do fundo sólido do logo (ausente = transparente) */
    val solid = ConcurrentHashMap<String, Int>()
}

class LogoCrop(private val url: String) : Transformation {
    override val cacheKey: String = "stp-logo-crop"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        return try {
            val n = 64
            val small = Bitmap.createScaledBitmap(input.copyIfHardware(), n, n, true)
            val px = IntArray(n * n)
            small.getPixels(px, 0, n, 0, 0, n, n)
            fun a(x: Int, y: Int) = AColor.alpha(px[y * n + x])
            var x0 = n; var y0 = n; var x1 = -1; var y1 = -1
            for (y in 0 until n) for (x in 0 until n) if (a(x, y) > 40) {
                if (x < x0) x0 = x; if (x > x1) x1 = x
                if (y < y0) y0 = y; if (y > y1) y1 = y
            }
            if (x1 < x0 || y1 < y0) return input
            // Fundo sólido? Meio de cada lado da caixa, um pouco para dentro (os cantos podem ser redondos)
            val mx = (x0 + x1) / 2
            val my = (y0 + y1) / 2
            val edges = listOf(px[(y0 + 1) * n + mx], px[(y1 - 1).coerceAtLeast(0) * n + mx], px[my * n + x0 + 1], px[my * n + (x1 - 1).coerceAtLeast(0)])
            val ref = edges[0]
            val solid = edges.all {
                AColor.alpha(it) > 230 &&
                    Math.abs(AColor.red(it) - AColor.red(ref)) + Math.abs(AColor.green(it) - AColor.green(ref)) + Math.abs(AColor.blue(it) - AColor.blue(ref)) < 40
            }
            if (solid) LogoTiles.solid[url] = AColor.rgb(AColor.red(ref), AColor.green(ref), AColor.blue(ref)) else LogoTiles.solid.remove(url)
            val w = x1 - x0 + 1
            val h = y1 - y0 + 1
            if (w >= n * 0.85 && h >= n * 0.85) return input
            val pad = if (solid) 0f else 0.02f
            val sx = max(0f, (x0.toFloat() / n - pad) * input.width).toInt()
            val sy = max(0f, (y0.toFloat() / n - pad) * input.height).toInt()
            val sw = min(input.width - sx, ((w.toFloat() / n + pad * 2) * input.width).toInt()).coerceAtLeast(1)
            val sh = min(input.height - sy, ((h.toFloat() / n + pad * 2) * input.height).toInt()).coerceAtLeast(1)
            Bitmap.createBitmap(input.copyIfHardware(), sx, sy, sw, sh)
        } catch (e: Exception) {
            input
        }
    }
}

private fun Bitmap.copyIfHardware(): Bitmap =
    if (android.os.Build.VERSION.SDK_INT >= 26 && config == Bitmap.Config.HARDWARE) copy(Bitmap.Config.ARGB_8888, false) else this

private val ambientCache = ConcurrentHashMap<String, Int>()

/** Matiz dominante (viva e luminosa) de uma imagem, ou null se é quase toda cinzenta. */
fun ambientColor(key: String, bitmap: Bitmap): Int? {
    ambientCache[key]?.let { return it }
    return try {
        val n = 32
        val small = Bitmap.createScaledBitmap(bitmap.copyIfHardware(), n, n, true)
        val px = IntArray(n * n)
        small.getPixels(px, 0, n, 0, 0, n, n)
        // Agrupa os píxeis vivos em 12 fatias de cor e fica com a mais pesada
        val r = DoubleArray(12); val g = DoubleArray(12); val b = DoubleArray(12); val w = DoubleArray(12)
        for (c in px) {
            val R = AColor.red(c); val G = AColor.green(c); val B = AColor.blue(c)
            val mx = max(R, max(G, B)); val mn = min(R, min(G, B))
            if (mx < 40 || mx - mn < 30) continue
            val ch = (mx - mn).toDouble()
            var h = when (mx) {
                R -> ((G - B) / ch) % 6
                G -> (B - R) / ch + 2
                else -> (R - G) / ch + 4
            }
            h = (h * 60 + 360) % 360
            val k = (ch / mx) * (mx / 255.0)
            val bin = (h / 30).toInt() % 12
            r[bin] += R * k; g[bin] += G * k; b[bin] += B * k; w[bin] += k
        }
        val top = w.indices.maxByOrNull { w[it] } ?: return null
        if (w[top] < 2) return null
        var rr = r[top] / w[top]; var gg = g[top] / w[top]; var bb = b[top] / w[top]
        val f = min(2.2, 210 / max(rr, max(gg, max(bb, 1.0))))
        rr = min(255.0, rr * f); gg = min(255.0, gg * f); bb = min(255.0, bb * f)
        AColor.rgb(rr.toInt(), gg.toInt(), bb.toInt()).also { ambientCache[key] = it }
    } catch (e: Exception) {
        null
    }
}
