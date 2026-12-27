import app.nanquim.engine.*
import app.nanquim.ui.Stage3
import app.nanquim.ui.Shot3
import java.io.*
import java.nio.*

/** HairViewKt pasta pedidos largura/altura: grava as malhas, a câmera e os sombreadores do app para ferramentas/modelos3d/cabelos_tela.py.
 * Cada linha dos pedidos: penteado|corpo|realismo 0 a 100|giro|zoom|inclinação|cor|pose|distância do topo ("t" na frente = do topo do cabelo). "*" no lugar do penteado = todos, na ordem do arquivo. */
fun main(a: Array<String>) { val dir = File(a[0]).apply { mkdirs(); listFiles()!!.forEach { it.delete() } }; val kit = File("app/src/main/assets/modelos/corpo.mc").inputStream().use { BodyKit(it) }; val h = File("app/src/main/assets/modelos/cabelos.mc").inputStream().use { Hair(it) }
    val st = Stage3 { }
    fun src(n: String, b: Boolean) = Stage3::class.java.getDeclaredMethod(n, Boolean::class.java).apply { isAccessible = true }.invoke(st, b) as String
    fun f(n: String) = Stage3::class.java.getDeclaredField(n).apply { isAccessible = true }.get(st) as String
    fun js(s: String) = "`" + s.replace("\\", "\\\\").replace("`", "\\`").replace("$", "\\$") + "`"
    File(dir, "sh.js").writeText("const SH={vb:${js(src("vs", false))},fb:${js(src("fs", false))},vh:${js(src("vs", true))},fh:${js(src("fs", true))},vd:${js(f("vd"))},fd:${js(f("fd"))}};")
    val jobs = File(a[1]).readLines().filter { it.isNotBlank() }.flatMap { l -> if (l.startsWith("*|")) h.styles.map { it.name + l.drop(1) } else listOf(l) }; val asp = a[2].toFloat(); val list = ArrayList<String>(); var tri = 0
    for ((n, j) in jobs.withIndex()) { val q = j.split('|'); val k = Figure.Kind.valueOf(q[1]).f; val real = q[2].toFloat() / 100; val r = kit.rest(k); val v = FloatArray(kit.mesh.size * 3); kit.mesh.run(r.v, v); kit.define(k, .4f)?.let { kit.raise(r.v, v, it) }; val body = Mesh3.build(v, null, kit.mesh.idx, false); val fk = r.fk(q.getOrNull(7)?.takeIf { it.isNotEmpty() }?.let { Ready3.valueOf(it).make(kit, r) } ?: Stance()); val b2 = if (q.getOrNull(7).isNullOrEmpty()) body else { val low = FloatArray(r.v.size); fk.skin(r.v, kit.bi, kit.bw, low); kit.mesh.run(low, v); Mesh3.build(v, null, kit.mesh.idx, false) }
        val t0 = System.nanoTime(); val worn = if (q[0] == "-") null else h.fit(kit, r, h.find(q[0])!!, real); val ms = (System.nanoTime() - t0) / 1e6; val m = if (worn == null) b2 else Wig(worn, Hair.Color.valueOf(q[6]).rgb).on(b2, fk); if (worn != null) { tri = maxOf(tri, worn.triangles); println("%-20s %-8s %3.0f%%  %6d tri %6d v  %.0f ms".format(q[0], q[1], real * 100, worn.triangles, worn.pos.size / 3, ms)) }
        val s = Scene3(Body.CORPO, Skin.SUPERFICIE); s.real = real; s.cam.focal = 85f; s.cam.center(m); s.cam.yaw = q[3].toFloat(); s.cam.pitch = q[5].toFloat(); s.cam.zoom = q[4].toFloat(); val head = r.jt(Bones.HEAD); if (s.cam.zoom > 1.2f) { val top = body.hi[1]; val o = q.getOrElse(8) { ".17" }; s.cam.at[1] = if (o[0] == 't') m.hi[1] - o.drop(1).toFloat() else top - o.toFloat(); s.cam.at[2] = head[2]; s.cam.at[0] = 0f }
        val t = Shot3(m, s, asp, true); val nv = m.pos.size / 3; val o = ByteBuffer.allocate(nv * 32 + m.idx.size * 4).order(ByteOrder.LITTLE_ENDIAN); m.pos.forEach { o.putFloat(it) }; m.nor.forEach { o.putFloat(it) }; if (m.col != null) o.put(m.col) else for (i in 0 until nv) o.putInt(-1); if (m.strand != null) o.put(m.strand) else for (i in 0 until nv) o.putInt(0); m.idx.forEach { o.putInt(it) }; File(dir, "m$n.bin").writeBytes(o.array())
        fun l(x: FloatArray) = x.joinToString(",", "[", "]")
        list.add("{nv:$nv,ni:${m.idx.size},at:${m.hairAt},col:${m.col != null},v:${l(t.view.v)},p:${l(t.view.p)},map:${l(t.map)},range:${t.range},depth:${t.depth},blur:${t.blur},dir:${l(t.dir)},power:${t.power},hard:${t.hard},soft:${t.soft},real:$real,crown:${l(m.crown?.let { M4.at(t.view.v, it[0], it[1], it[2]).copyOf(3) } ?: FloatArray(3))},name:'${q[0]} ${(real * 100).toInt()}'}") }
    File(dir, "jobs.js").writeText("const JOBS=[${list.joinToString(",\n")}];"); println("pior $tri") }
