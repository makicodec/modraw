import java.security.MessageDigest
import java.util.Properties

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

// A chave fica em chave/, que o git ignora. Sem ela o app monta, mas não instala por cima das versões anteriores.
val chave = Properties().apply { rootProject.file("chave/chave.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }
// github.dono no gradle.properties: vazio desliga o botão Atualizar
val dono = (findProperty("github.dono") as String?).orEmpty().trim()

android {
    namespace = "app.nanquim"; compileSdk = 34
    defaultConfig {
        applicationId = "app.nanquim"; minSdk = 26; targetSdk = 34; versionCode = 10; versionName = "0.10"
        manifestPlaceholders["atualizacao"] = if (dono.isEmpty()) "" else "https://github.com/$dono/modraw/releases/latest/download/versao.json"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    kotlinOptions { jvmTarget = "1.8" }
    lint { checkReleaseBuilds = false }
    signingConfigs { if (!chave.isEmpty) create("modraw") { storeFile = rootProject.file("chave/" + chave.getProperty("arquivo")); storePassword = chave.getProperty("senha"); keyAlias = chave.getProperty("apelido"); keyPassword = chave.getProperty("senha") } }
    buildTypes { all { if (!chave.isEmpty) signingConfig = signingConfigs.getByName("modraw") } }
}

/** Monta a versão e deixa em dist/ os dois arquivos que vão para o GitHub: Modraw.apk e versao.json. */
tasks.register("publicar") {
    group = "modraw"; dependsOn("assembleRelease")
    doLast {
        if (chave.isEmpty) throw GradleException("Falta a pasta chave/: sem ela a atualização não instala por cima da versão anterior.")
        if (dono.isEmpty()) throw GradleException("Preencha github.dono no gradle.properties com o seu usuário do GitHub.")
        val dir = rootProject.file("dist"); dir.mkdirs(); val apk = File(dir, "Modraw.apk")
        layout.buildDirectory.file("outputs/apk/release/app-release.apk").get().asFile.copyTo(apk, true)
        val sha = MessageDigest.getInstance("SHA-256").digest(apk.readBytes()).joinToString("") { "%02x".format(it) }
        val novas = rootProject.file("novidades.txt").readLines().map { it.trim() }.filter { it.isNotEmpty() }
        val v = android.defaultConfig
        File(dir, "versao.json").writeText(groovy.json.JsonOutput.toJson(linkedMapOf("codigo" to v.versionCode, "versao" to v.versionName, "arquivo" to "Modraw.apk", "sha256" to sha, "novidades" to novas)))
        println("Pronto em dist/: Modraw.apk e versao.json (versão ${v.versionName})")
    }
}
