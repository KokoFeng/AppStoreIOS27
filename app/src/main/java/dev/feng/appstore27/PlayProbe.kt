package dev.feng.appstore27

import dalvik.system.DexFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.lang.reflect.Modifier
import java.util.Collections

/**
 * Probe GPlayAPI di dalam Feng App Store: tanpa login Google, tanpa dispenser, tanpa server Aurora.
 * Memakai refleksi sehingga tidak bergantung pada signature yang belum terverifikasi.
 */
object PlayProbe {
    private fun names(): List<String> {
        @Suppress("DEPRECATION")
        val df = DexFile(Store.ctx.packageCodePath)
        return Collections.list(df.entries()).filter { it.startsWith("com.aurora.gplayapi") }.sorted()
    }

    private fun sig(m: java.lang.reflect.Method) =
        "  ${m.returnType.simpleName} ${m.name}(${m.parameterTypes.joinToString { it.simpleName }})"

    suspend fun scan(): List<String> = withContext(Dispatchers.IO) {
        val out = ArrayList<String>()
        try {
            val all = names()
            out.add("== ${all.size} class di com.aurora.gplayapi ==")
            val top = all.filter { !it.contains('$') }
            out.add("-- helpers --")
            top.filter { it.contains(".helpers") }.forEach { n ->
                out.add(n.removePrefix("com.aurora.gplayapi."))
                try {
                    val c = Class.forName(n)
                    c.declaredConstructors.forEach { out.add("  <init>(${it.parameterTypes.joinToString { p -> p.simpleName }})") }
                    c.declaredMethods.filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }
                        .sortedBy { it.name }.forEach { out.add(sig(it)) }
                } catch (t: Throwable) {
                    out.add("  (tidak bisa dimuat: $t)")
                }
            }
            out.add("-- data/models --")
            out.add(top.filter { it.contains(".data.models") }.joinToString(", ") { it.substringAfterLast('.') })
        } catch (t: Throwable) {
            out.add("ERROR: $t")
        }
        out
    }

    private fun instance(c: Class<*>): Any? {
        try { return c.getField("INSTANCE").get(null) } catch (_: Throwable) { }
        return try {
            val k = c.declaredConstructors.firstOrNull { it.parameterCount == 0 } ?: return null
            k.isAccessible = true
            k.newInstance()
        } catch (_: Throwable) { null }
    }

    suspend fun webTest(): List<String> = withContext(Dispatchers.IO) {
        val out = ArrayList<String>()
        try {
            val web = names().filter { !it.contains('$') && it.contains(".helpers.web") }
            if (web.isEmpty()) { out.add("Tidak ada helper Web di versi ini."); return@withContext out }
            out.add("== ${web.size} helper Web ==")
            web.forEach { n ->
                out.add(n.removePrefix("com.aurora.gplayapi."))
                val c = try { Class.forName(n) } catch (t: Throwable) { out.add("  tidak bisa dimuat: $t"); return@forEach }
                val inst = instance(c)
                if (inst == null) { out.add("  butuh argumen konstruktor"); return@forEach }
                c.methods.filter {
                    it.parameterCount in 1..2 && it.parameterTypes.all { t -> t == String::class.java } &&
                        (it.name.startsWith("search") || it.name.startsWith("get"))
                }.forEach { m ->
                    try {
                        val args = Array(m.parameterCount) { i -> if (i == 0) "firefox" else "" }
                        out.add("  ${m.name}(${args.joinToString { "\"$it\"" }}) -> ${m.invoke(inst, *args).toString().take(400)}")
                    } catch (t: Throwable) {
                        out.add("  ${m.name} GAGAL: ${t.cause ?: t}")
                    }
                }
            }
        } catch (t: Throwable) {
            out.add("ERROR: $t")
        }
        out
    }
}
