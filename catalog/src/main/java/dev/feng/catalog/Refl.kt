package dev.feng.catalog

/** Pembaca properti via refleksi: tidak crash bila field tidak ada di versi GPlayAPI yang dipakai. */
internal object Refl {
    private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

    fun get(o: Any?, vararg names: String): Any? {
        if (o == null) return null
        for (n in names) {
            for (cand in listOf("get" + cap(n), n, "is" + cap(n))) {
                try {
                    val m = o.javaClass.methods.firstOrNull { it.name == cand && it.parameterCount == 0 } ?: continue
                    val v = m.invoke(o)
                    if (v != null) return v
                } catch (_: Throwable) {
                }
            }
        }
        return null
    }

    fun str(o: Any?, vararg names: String): String = get(o, *names)?.toString()?.takeIf { it != "null" } ?: ""
    fun long(o: Any?, vararg names: String): Long = (get(o, *names) as? Number)?.toLong() ?: str(o, *names).toLongOrNull() ?: 0L
    fun double(o: Any?, vararg names: String): Double = (get(o, *names) as? Number)?.toDouble() ?: 0.0

    fun list(o: Any?): List<Any> = when (o) {
        is Collection<*> -> o.filterNotNull()
        is Array<*> -> o.filterNotNull()
        is Iterable<*> -> o.filterNotNull()
        else -> emptyList()
    }
}
