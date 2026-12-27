package app.nanquim.ui

import android.graphics.*
import android.graphics.drawable.Drawable

/** Ícones próprios em grade 24×24. Comandos: M x y, L x y, Q, C, Z, O cx cy r (círculo), F (preenche o que vem depois), S (volta ao traço). */
class Icon(name: String, var color: Int) : Drawable() {
    private val st = Path(); private val fl = Path(); private val p = Paint(1).apply { strokeWidth = 1.7f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    init {
        val t = (D[name] ?: D["dot"]!!).split(' '); var i = 0; var q = st
        fun f(): Float = t[i++].toFloat()
        while (i < t.size) when (t[i++]) { "M" -> q.moveTo(f(), f()); "L" -> q.lineTo(f(), f()); "Q" -> q.quadTo(f(), f(), f(), f()); "C" -> q.cubicTo(f(), f(), f(), f(), f(), f()); "Z" -> q.close(); "O" -> q.addCircle(f(), f(), f(), Path.Direction.CW); "F" -> q = fl; "S" -> q = st }
    }
    override fun draw(c: Canvas) { c.save(); c.translate(bounds.left.toFloat(), bounds.top.toFloat()); c.scale(bounds.width() / 24f, bounds.height() / 24f); p.color = color; p.style = Paint.Style.STROKE; c.drawPath(st, p); p.style = Paint.Style.FILL; c.drawPath(fl, p); c.restore() }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("") override fun getOpacity() = PixelFormat.TRANSLUCENT
    override fun getIntrinsicWidth() = 24
    override fun getIntrinsicHeight() = 24
    companion object {
        private val D = mapOf(
            "dot" to "F O 12 12 3",
            "axis" to "M 5 3 L 5 19 L 21 19 M 5 19 L 18 6 M 18 6 L 13.5 6.8 M 18 6 L 17.2 10.5",
            "bounds" to "M 4 8 L 4 4 L 8 4 M 16 4 L 20 4 L 20 8 M 20 16 L 20 20 L 16 20 M 8 20 L 4 20 L 4 16 M 8 12 L 16 12 M 8 12 L 10 10 M 8 12 L 10 14 M 16 12 L 14 10 M 16 12 L 14 14",
            "contrast" to "O 12 12 8 F M 12 4 C 16.4 4 20 7.6 20 12 C 20 16.4 16.4 20 12 20 Z",
            "filter" to "M 4 5 L 20 5 L 14 12.5 L 14 19 L 10 17 L 10 12.5 Z",
            "grid" to "M 4 4 L 20 4 L 20 20 L 4 20 Z M 9.3 4 L 9.3 20 M 14.7 4 L 14.7 20 M 4 9.3 L 20 9.3 M 4 14.7 L 20 14.7",
            "help" to "O 12 12 8.5 M 9.5 9.5 C 9.5 6.5 14.5 6.5 14.5 9.7 C 14.5 11.8 12 11.8 12 14 F O 12 16.8 1",
            "light" to "O 12 12 4 M 12 3 L 12 5 M 12 19 L 12 21 M 3 12 L 5 12 M 19 12 L 21 12 M 5.6 5.6 L 7 7 M 17 17 L 18.4 18.4 M 18.4 5.6 L 17 7 M 7 17 L 5.6 18.4",
            "rotate" to "M 19 12 C 19 16 16 19 12 19 C 8 19 5 16 5 12 C 5 8 8 5 12 5 C 14.5 5 16.5 6 18 8 M 18.5 4 L 18.3 8.3 L 14 8",
            "smudge" to "M 5 19 C 8 19 6 13 10 13 C 14 13 12 19 16 18 C 19 17 18 13 20 12 M 6 9 C 9 9 9 5 12 5 C 14 5 14 8 17 7",
            "sort" to "M 5 19 L 5 15 M 10 19 L 10 11 M 15 19 L 15 7 M 20 19 L 20 4",
            "star" to "M 12 3.5 L 14.6 9.2 L 20.7 9.8 L 16.1 13.9 L 17.4 20 L 12 16.9 L 6.6 20 L 7.9 13.9 L 3.3 9.8 L 9.4 9.2 Z",
            "pen" to "M 4 20 L 6 13 L 14 4 L 20 10 L 11 18 Z M 4 20 L 11 13 F O 12 12 1.6",
            "pencil" to "M 4 20 L 5 15 L 16 4 L 20 8 L 9 19 Z M 13.5 6.5 L 17.5 10.5 M 5 15 L 9 19",
            "sut" to "M 12 3 L 12 13 M 8.5 9.5 L 12 13 L 15.5 9.5 M 5 12 L 5 19 C 5 20.1 5.9 21 7 21 L 17 21 C 18.1 21 19 20.1 19 19 L 19 12",
            "krita" to "M 12 21 L 12 12 M 12 12 C 9 9 10 6 12 3 C 14 6 15 9 12 12 M 9 21 L 6 13 M 6 13 C 3 11 2 9 3 5 C 6 7 7.5 9.5 6 13 M 15 21 L 18 13 M 18 13 C 21 11 22 9 21 5 C 18 7 16.5 9.5 18 13",
            "brush" to "M 20 4 L 11 12 M 20 4 L 13 14 M 11 12 L 13 14 M 11 12 C 7 12 8 17 4 19 C 8 21 13 19 13 14",
            "air" to "M 9 10 L 17 10 L 17 21 L 9 21 Z M 11 10 L 11 6 L 15 6 L 15 10 F O 7 6 1 O 4 4 1 O 4 8 1 O 7 3 .8",
            "deco" to "M 12 3 L 14 9 L 20 9 L 15 13 L 17 19 L 12 15.5 L 7 19 L 9 13 L 4 9 L 10 9 Z",
            "eraser" to "M 9 19 L 4 14 L 14 4 L 20 10 L 11 19 Z M 8.5 9.5 L 14.5 15.5 M 9 19 L 20 19",
            "blend" to "M 12 3 C 7 9 6 11 6 14 C 6 18 9 20 12 20 C 15 20 18 18 18 14 C 18 11 17 9 12 3 Z M 9 14 C 9 16 10 17 12 17",
            "liquify" to "M 3 8 C 8 4 9 12 13 9 C 16 6 18 7 21 9 M 3 14 C 8 10 9 18 13 15 C 16 12 18 13 21 15 M 3 20 C 7 17 10 22 13 20",
            "move" to "M 12 3 L 12 21 M 3 12 L 21 12 M 9 6 L 12 3 L 15 6 M 9 18 L 12 21 L 15 18 M 6 9 L 3 12 L 6 15 M 18 9 L 21 12 L 18 15",
            "transform" to "M 6 6 L 18 6 L 18 18 L 6 18 Z F O 6 6 2 O 18 6 2 O 18 18 2 O 6 18 2",
            "select" to "M 4 8 L 4 4 L 8 4 M 11 4 L 13 4 M 16 4 L 20 4 L 20 8 M 20 11 L 20 13 M 20 16 L 20 20 L 16 20 M 13 20 L 11 20 M 8 20 L 4 20 L 4 16 M 4 13 L 4 11",
            "wand" to "M 4 20 L 14 10 M 17 3 L 17 7 M 15 5 L 19 5 M 20 10 L 20 13 M 18.5 11.5 L 21.5 11.5 M 10 4 L 10 6 M 9 5 L 11 5",
            "bucket" to "M 5 12 L 12 5 L 19 12 L 12 19 Z M 9 2 L 12 5 M 5 12 L 19 12 M 21 15 C 19 18 20 20 21 20 C 22 20 23 18 21 15",
            "gradient" to "M 3 6 L 21 6 L 21 18 L 3 18 Z F M 3 6 L 9 6 L 9 18 L 3 18 Z M 11 6 L 13 6 L 13 18 L 11 18 Z M 16 6 L 17 6 L 17 18 L 16 18 Z",
            "shape" to "M 3 11 L 13 11 L 13 21 L 3 21 Z O 15 9 6",
            "text" to "M 5 6 L 5 4 L 19 4 L 19 6 M 12 4 L 12 20 M 9 20 L 15 20",
            "balloon" to "M 12 4 C 6 4 3 7 3 11 C 3 14 5 16 8 17 L 7 21 L 12 17.5 C 18 17.5 21 15 21 11 C 21 7 18 4 12 4 Z",
            "panel" to "M 3 3 L 21 3 L 21 21 L 3 21 Z M 3 11 L 21 11 M 13 3 L 11 11 M 9 11 L 9 21",
            "ruler" to "M 3 16 L 16 3 L 21 8 L 8 21 Z M 7 12 L 9 14 M 10 9 L 13 12 M 13 6 L 15 8",
            "sym" to "M 12 2 L 12 5 M 12 8 L 12 11 M 12 14 L 12 17 M 12 20 L 12 22 M 9 6 L 9 18 L 3 18 Z F M 15 6 L 15 18 L 21 18 Z",
            "crop" to "M 7 2 L 7 17 L 22 17 M 2 7 L 17 7 L 17 22",
            "pick" to "M 13 7 L 17 11 M 15 9 L 6 18 L 4 20 L 5 17 L 13 9 M 14 6 C 16 3 18 3 20 4 C 21 6 21 8 18 10 Z",
            "hand" to "M 7 13 L 7 6 C 7 4.5 9.5 4.5 9.5 6 L 9.5 11 M 9.5 11 L 9.5 4 C 9.5 2.5 12 2.5 12 4 L 12 11 M 12 11 L 12 5 C 12 3.5 14.5 3.5 14.5 5 L 14.5 11 M 14.5 11 L 14.5 7 C 14.5 5.5 17 5.5 17 7 L 17 15 C 17 19 15 21 12 21 C 8 21 7 18 4 14 C 3.5 12.5 5.5 12 7 14",
            "vector" to "M 4 18 C 6 6 18 18 20 6 M 2.5 16.5 L 5.5 16.5 L 5.5 19.5 L 2.5 19.5 Z M 18.5 4.5 L 21.5 4.5 L 21.5 7.5 L 18.5 7.5 Z",
            "undo" to "M 8 5 L 4 9 L 8 13 M 4 9 L 14 9 C 21 9 21 19 14 19 L 9 19", "redo" to "M 16 5 L 20 9 L 16 13 M 20 9 L 10 9 C 3 9 3 19 10 19 L 15 19",
            "layers" to "M 12 3 L 21 8 L 12 13 L 3 8 Z M 3 12 L 12 17 L 21 12 M 3 16 L 12 21 L 21 16",
            "color" to "O 12 12 9 F M 12 12 L 12 3 C 17 3 21 7 21 12 Z M 12 12 L 12 21 C 7 21 3 17 3 12 Z",
            "tune" to "M 4 7 L 13 7 M 19 7 L 20 7 M 4 17 L 6 17 M 12 17 L 20 17 O 16 7 2.5 O 9 17 2.5",
            "eye" to "M 2 12 C 6 5 18 5 22 12 C 18 19 6 19 2 12 Z O 12 12 3", "eyeoff" to "M 3 12 C 7 17 17 17 21 12 M 6 15 L 4 18 M 12 16 L 12 19 M 18 15 L 20 18",
            "plus" to "M 12 5 L 12 19 M 5 12 L 19 12", "minus" to "M 5 12 L 19 12", "close" to "M 6 6 L 18 18 M 18 6 L 6 18", "check" to "M 5 13 L 10 18 L 19 7", "down" to "M 6 9 L 12 15 L 18 9", "up" to "M 6 15 L 12 9 L 18 15", "right" to "M 9 6 L 15 12 L 9 18", "left" to "M 15 6 L 9 12 L 15 18",
            "folder" to "M 3 6 L 10 6 L 12 8 L 21 8 L 21 19 L 3 19 Z", "mask" to "M 3 5 L 21 5 L 21 19 L 3 19 Z F O 12 12 4", "trash" to "M 4 7 L 20 7 M 9 7 L 9 4 L 15 4 L 15 7 M 6 7 L 7 21 L 17 21 L 18 7 M 10 11 L 10 17 M 14 11 L 14 17",
            "dup" to "M 8 8 L 20 8 L 20 20 L 8 20 Z M 16 8 L 16 4 L 4 4 L 4 16 L 8 16", "merge" to "M 12 3 L 12 14 M 8 10 L 12 14 L 16 10 M 4 19 L 20 19", "menu" to "M 4 7 L 20 7 M 4 12 L 20 12 M 4 17 L 20 17", "more" to "F O 5 12 1.7 O 12 12 1.7 O 19 12 1.7",
            "clip" to "M 6 4 L 6 14 L 14 14 M 10 10 L 14 14 L 10 18 M 18 6 L 18 18", "alock" to "M 3 3 L 21 3 L 21 21 L 3 21 Z F M 3 3 L 12 3 L 12 12 L 3 12 Z M 12 12 L 21 12 L 21 21 L 12 21 Z", "pin" to "M 9 3 L 15 3 L 15 10 L 18 14 L 6 14 L 9 10 Z M 12 14 L 12 21", "unlock" to "M 5 11 L 19 11 L 19 21 L 5 21 Z M 8 11 L 8 6 C 8 1 15 1 16 5", "lock" to "M 5 11 L 19 11 L 19 21 L 5 21 Z M 8 11 L 8 7 C 8 2 16 2 16 7 L 16 11",
            "pause" to "F M 7 5 L 10 5 L 10 19 L 7 19 Z M 14 5 L 17 5 L 17 19 L 14 19 Z", "skip" to "M 18 5 L 18 19 F M 5 5 L 15 12 L 5 19 Z", "sound" to "M 4 9 L 8 9 L 13 5 L 13 19 L 8 15 L 4 15 Z M 16 9 C 18 11 18 13 16 15 M 18.5 6.5 C 22 10 22 14 18.5 17.5", "mute" to "M 4 9 L 8 9 L 13 5 L 13 19 L 8 15 L 4 15 Z M 16 9.5 L 21 14.5 M 21 9.5 L 16 14.5",
            "rotl" to "M 5 4 L 5 9 L 10 9 M 5 9 C 8 4 15 4 18 8 C 21 13 18 19 12 19 C 9 19 7 18 5.5 16", "rotr" to "M 19 4 L 19 9 L 14 9 M 19 9 C 16 4 9 4 6 8 C 3 13 6 19 12 19 C 15 19 17 18 18.5 16", "clock" to "O 12 12 9 M 12 7 L 12 12 L 15.5 14", "cube" to "M 12 3 L 20 7.5 L 20 16.5 L 12 21 L 4 16.5 L 4 7.5 Z M 4 7.5 L 12 12 L 20 7.5 M 12 12 L 12 21", "tone" to "O 12 12 9 F M 12 3 C 17 3 21 7 21 12 C 21 17 17 21 12 21 Z",
            "ref" to "M 6 21 L 6 3 M 6 4 L 19 4 L 15 9 L 19 14 L 6 14", "draft" to "M 4 20 L 5 16 L 16 5 L 19 8 L 8 19 Z M 13 20 L 14 20 M 17 20 L 18 20", "stab" to "M 3 8 L 5 5 L 7 11 L 9 5 L 11 11 L 13 6 L 14 9 M 3 18 C 8 13 14 13 21 18",
            "stylus" to "M 17 3 L 21 7 L 10 18 L 5 19 L 6 14 Z M 3 22 C 9 20 14 23 21 20", "flip" to "M 12 3 L 12 21 M 9 7 L 3 12 L 9 17 Z M 15 7 L 21 12 L 15 17 Z", "home" to "M 3 11 L 12 4 L 21 11 M 6 9 L 6 20 L 18 20 L 18 9", "fit" to "M 4 9 L 4 4 L 9 4 M 15 4 L 20 4 L 20 9 M 20 15 L 20 20 L 15 20 M 9 20 L 4 20 L 4 15",
            "persp" to "M 2 8 L 22 8 M 12 8 L 2 20 M 12 8 L 9 20 M 12 8 L 15 20 M 12 8 L 22 20", "snap" to "M 3 21 L 14.5 9.5 M 3 13 L 13 8 M 11 21 L 16 11 F O 17.5 6.5 3",
            "play" to "F M 7 4 L 20 12 L 7 20 Z", "stop" to "F M 6 6 L 18 6 L 18 18 L 6 18 Z", "onion" to "O 9 12 6 O 15 12 6", "wheel" to "O 12 12 9 O 12 12 4 M 12 3 L 12 8 M 12 16 L 12 21 M 3 12 L 8 12 M 16 12 L 21 12", "image" to "M 3 4 L 21 4 L 21 20 L 3 20 Z M 3 17 L 9 11 L 13 15 L 16 12 L 21 17 O 16 8 1.5", "save" to "M 4 4 L 17 4 L 20 7 L 20 20 L 4 20 Z M 8 4 L 8 9 L 15 9 L 15 4 M 7 20 L 7 13 L 17 13 L 17 20"
        )
    }
}
