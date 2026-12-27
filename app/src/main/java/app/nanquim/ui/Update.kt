package app.nanquim.ui

import android.app.Activity
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.LinearLayout
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Atualização pelo próprio app. O endereço fica no AndroidManifest (meta-data "update") e aponta para um versao.json:
 * {"codigo":3,"versao":"0.3","arquivo":"Modraw.apk","sha256":"…","novidades":["…"]}
 * O Android só aceita a versão nova se ela tiver a mesma assinatura da instalada, e os desenhos são mantidos.
 */
object Update {
    class Info(val code: Int, val name: String, val url: String, val sha: String, val news: List<String>)
    private val ui = Handler(Looper.getMainLooper())
    var onState: ((String) -> Unit)? = null
    @Suppress("DEPRECATION") fun code(x: Context) = x.packageManager.getPackageInfo(x.packageName, 0).versionCode
    fun version(x: Context): String = x.packageManager.getPackageInfo(x.packageName, 0).versionName ?: "?"
    var fake: String? = null                      // só para os testes
    fun base(x: Context): String = fake ?: x.packageManager.getApplicationInfo(x.packageName, PackageManager.GET_META_DATA).metaData?.getString("update").orEmpty()

    fun parse(s: String, base: String): Info { val j = JSONObject(s); val n = j.optJSONArray("novidades"); val sha = j.getString("sha256").lowercase(); require(sha.length == 64) { "arquivo de versão incompleto" }
        return Info(j.getInt("codigo"), j.getString("versao"), URL(URL(base), j.getString("arquivo")).toString(), sha, List(n?.length() ?: 0) { n!!.getString(it) }) }
    private fun conn(u: String): HttpURLConnection { val c = URL(u).openConnection() as HttpURLConnection; c.connectTimeout = 15000; c.readTimeout = 20000; c.useCaches = false; c.setRequestProperty("User-Agent", "app"); if (c.responseCode != 200) throw IllegalStateException("resposta ${c.responseCode}"); return c }
    fun check(u: String): Info = parse(conn(u).inputStream.use { it.readBytes().toString(Charsets.UTF_8) }, u)
    fun download(i: Info, to: File, prog: (Int) -> Unit) { val c = conn(i.url); val tot = c.contentLength; val md = MessageDigest.getInstance("SHA-256"); var n = 0L; var last = -1
        c.inputStream.use { s -> to.outputStream().use { o -> val b = ByteArray(65536); while (true) { val r = s.read(b); if (r < 0) break; o.write(b, 0, r); md.update(b, 0, r); n += r; val p = if (tot > 0) (n * 100 / tot).toInt() else 0; if (p != last) { last = p; prog(p) } } } }
        if (md.digest().joinToString("") { "%02x".format(it) } != i.sha) { to.delete(); throw IllegalStateException("o arquivo chegou incompleto") } }

    fun install(x: Context, f: File) { val pi = x.packageManager.packageInstaller; val p = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL); p.setAppPackageName(x.packageName); p.setSize(f.length())
        if (Build.VERSION.SDK_INT >= 31) try { p.javaClass.getMethod("setRequireUserAction", Int::class.javaPrimitiveType).invoke(p, 2) } catch (e: Exception) { }
        val id = pi.createSession(p); pi.openSession(id).use { s -> s.openWrite("app", 0, f.length()).use { o -> f.inputStream().use { it.copyTo(o) }; s.fsync(o) }
            s.commit(PendingIntent.getBroadcast(x, id, Intent(x, UpdateReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) 1 shl 25 else 0)).intentSender) } }

    /** Janela única: procura, mostra o que mudou, baixa e instala. save() guarda o desenho aberto antes de instalar. */
    fun open(a: Activity, save: (() -> Unit) -> Unit = { it() }): android.app.Dialog = a.sheet("Atualizar o aplicativo") { d ->
        val box = this; val url = base(a); var alive = true; d.setOnDismissListener { alive = false; onState = null }
        fun show(f: LinearLayout.() -> Unit) { if (!alive || a.isFinishing) return; box.removeAllViews(); box.addView(a.col { setPadding(a.dp(14), 0, a.dp(14), a.dp(8)); f() }, lp(MP, WC)) }
        fun LinearLayout.txt(s: String, big: Boolean = false) = addView(a.label(s, if (big) 16f else 14f, if (big) Th.p.text else Th.p.muted, big).apply { setPadding(0, a.dp(4), 0, a.dp(4)) })
        fun LinearLayout.go(s: String, f: () -> Unit) = addView(a.btn(s, true, f), lp(MP, WC).apply { topMargin = a.dp(12) })
        fun bg(f: () -> Unit) = Thread { try { f() } catch (e: Throwable) { ui.post { show { txt("Não deu certo", true); txt(if (e is java.io.IOException) "Confira a internet do tablet e tente de novo." else "Motivo: ${e.message}."); go("Tentar de novo") { d.dismiss(); open(a, save) } } } } }.start()
        fun get(i: Info) { if (!a.packageManager.canRequestPackageInstalls()) { show { txt("Falta uma permissão, só na primeira vez", true); txt("Na próxima tela, ligue “Permitir desta fonte” para o Modraw, volte para cá e toque em Atualizar."); go("Abrir permissão") { a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.packageName))) }; addView(a.btn("Atualizar") { get(i) }, lp(MP, WC).apply { topMargin = a.dp(8) }) }; return }
            val t = a.label("Baixando…", 16f, bold = true); show { addView(t); txt("Seus desenhos continuam salvos.") }
            bg { val f = File(a.cacheDir, "novo.apk"); download(i, f) { p -> ui.post { t.text = "Baixando… $p%" } }; ui.post { t.text = "Salvando o desenho e instalando…"; save { onState = { m -> ui.post { show { txt("Não instalou", true); txt(m); go("Tentar de novo") { get(i) } } } }; bg { install(a, f) } } } } }
        if (url.isEmpty()) show { txt("Versão instalada: ${version(a)}", true); txt("Esta versão ainda não tem um endereço de atualização.") }
        else { show { txt("Procurando versão nova…", true) }
            bg { val i = check(url); ui.post { show { if (i.code <= code(a)) { txt("O Modraw está atualizado", true); txt("Versão instalada: ${version(a)}") } else { txt("Versão ${i.name} disponível", true); txt("Você está na ${version(a)}."); for (n in i.news) txt("•  $n"); go("Atualizar") { get(i) } } } } } }
    }
}

class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(x: Context, i: Intent) { when (val s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
        PackageInstaller.STATUS_SUCCESS -> { }
        PackageInstaller.STATUS_PENDING_USER_ACTION -> @Suppress("DEPRECATION") i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let { x.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        else -> Update.onState?.invoke(when (s) { PackageInstaller.STATUS_FAILURE_ABORTED -> "A instalação foi cancelada."; PackageInstaller.STATUS_FAILURE_STORAGE -> "Falta espaço no aparelho."; PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "A versão nova não combina com a instalada."; else -> "O Android recusou o arquivo." })
    } }
}
