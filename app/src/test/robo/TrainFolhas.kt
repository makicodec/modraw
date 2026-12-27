import app.nanquim.engine.*
import java.awt.*
import java.awt.geom.*
import java.awt.image.BufferedImage
import java.io.File
import java.util.Random
import kotlin.math.*

/** Folha de desenho em Java comum, para ver os exercícios sem Android. */
class Folha(val g: Graphics2D, override val d: Float) : Board {
    init { g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON) }
    var bad = 0; private fun ok(vararg v: Float) { if (v.any { !it.isFinite() }) bad++ }
    private fun pen(w: Float, dash: Boolean) = if (dash) BasicStroke(w * d, 1, 1, 10f, floatArrayOf(6 * d, 5 * d), 0f) else BasicStroke(w * d, 1, 1)
    override fun line(x0: Float, y0: Float, x1: Float, y1: Float, col: Int, w: Float, dash: Boolean) { ok(x0, y0, x1, y1); g.color = Color(col, true); g.stroke = pen(w, dash); g.draw(Line2D.Float(x0, y0, x1, y1)) }
    override fun path(p: FloatArray, fill: Int, col: Int, w: Float, close: Boolean, dash: Boolean) { ok(*p); val q = Path2D.Float(); q.moveTo(p[0], p[1]); for (i in 2 until p.size step 2) q.lineTo(p[i], p[i + 1]); if (close) q.closePath(); if (fill != 0) { g.color = Color(fill, true); g.fill(q) }; if (col != 0) { g.color = Color(col, true); g.stroke = pen(w, dash); g.draw(q) } }
    override fun oval(x: Float, y: Float, rx: Float, ry: Float, fill: Int, col: Int, w: Float) { ok(x, y, rx, ry); val e = Ellipse2D.Float(x - rx, y - ry, 2 * rx, 2 * ry); if (fill != 0) { g.color = Color(fill, true); g.fill(e) }; if (col != 0) { g.color = Color(col, true); g.stroke = pen(w, false); g.draw(e) } }
    override fun tag(t: String, x: Float, y: Float, col: Int) { g.font = Font("SansSerif", Font.BOLD, (12.5f * d).roundToInt()); val m = g.fontMetrics; val w = m.stringWidth(t); g.color = Color(255, 255, 255, 230); g.fill(RoundRectangle2D.Float(x - w / 2 - 6 * d, y - 11 * d, w + 12 * d, 22 * d, 12 * d, 12 * d)); g.color = Color(col, true); g.drawString(t, x - w / 2, y + (m.ascent - m.descent) / 2f) }
    override fun num(t: String, x: Float, y: Float) { g.font = Font("SansSerif", Font.BOLD, (12 * d).roundToInt()); val m = g.fontMetrics; g.color = Color.WHITE; g.drawString(t, x - m.stringWidth(t) / 2f, y + (m.ascent - m.descent) / 2f) }
    override fun man(x: Float, y: Float, h: Float, col: Int) { g.color = Color(col, true); g.fill(Ellipse2D.Float(x - h * .068f, y - h, h * .136f, h * .136f)); g.fill(Rectangle2D.Float(x - h * .1f, y - h * .85f, h * .2f, h * .4f)); g.fill(Rectangle2D.Float(x - h * .075f, y - h * .46f, h * .06f, h * .46f)); g.fill(Rectangle2D.Float(x + h * .015f, y - h * .46f, h * .06f, h * .46f)) }
    override fun image(px: IntArray, pw: Int, ph: Int, x: Float, y: Float, w: Float, h: Float) { ok(x, y, w, h); val b = BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB); b.setRGB(0, 0, pw, ph, px, 0, pw); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); g.drawImage(b, AffineTransform(w / pw, 0f, 0f, h / ph, x, y), null) }
}

/** Desenha todos os exercícios em folhas PNG. Uso: pasta [módulos]. */
fun main(a: Array<String>) {
    for (m in Trainer.mods) if (a.size < 2 || m.id in a[1]) { val l = m.all.map { e -> e.label to { lv: Int, w: Float, h: Float, done: Boolean, f: Folha -> val t = e.make(Gen(Random(lv * 7L + 3), w, h, lv, 1f)); t.show(f, false.let { done }); if (!done) for (p in t.pegs) f.dot(p.x, p.y, 9f, Tint.ORANGE) } } + m.pages.map { p -> "Lição: " + p.name to { _: Int, w: Float, h: Float, _: Boolean, f: Folha -> val t = p.make(Gen(Random(3), w, h, 1, 1f)); t.show(f, false); for (q in t.pegs) f.dot(q.x, q.y, 9f, Tint.ORANGE) } }
        val w = 440; val h = 380; val per = 4; for ((pg, part) in l.chunked(per).withIndex()) { val im = BufferedImage(4 * (w + 8), part.size * (h + 30), BufferedImage.TYPE_INT_RGB); val g = im.createGraphics(); g.color = Color(0xbb, 0xbb, 0xbb); g.fillRect(0, 0, im.width, im.height); for ((j, x) in part.withIndex()) for (i in 0..3) { val b = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); val q = b.createGraphics(); q.color = Color(0xfb, 0xfb, 0xf7); q.fillRect(0, 0, w, h); val f = Folha(q, .75f); x.second(if (i == 3) 1 else i, w.toFloat(), h.toFloat(), i == 3, f); g.drawImage(b, i * (w + 8), j * (h + 30) + 24, null); g.color = Color.BLACK; g.font = Font("SansSerif", Font.BOLD, 15); g.drawString(x.first + listOf(" (fácil)", " (médio)", " (difícil)", " (corrigido)")[i], i * (w + 8) + 6, j * (h + 30) + 18) }; File(a[0]).mkdirs(); javax.imageio.ImageIO.write(im, "png", File(a[0], "${m.id}-$pg.png")) } }
}
