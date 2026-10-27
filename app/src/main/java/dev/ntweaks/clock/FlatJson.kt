package dev.ntweaks.clock

/** One flat JSON object of strings, numbers and booleans. org.json is only a stub in JVM tests, hence this. */
object FlatJson {
    fun encode(m: Map<String, Any?>): String = m.entries.mapNotNull { (k, v) ->
        val value = when (v) {
            is String -> quote(v)
            is Float -> if (v.isFinite()) v.toString() else null
            is Int, is Long, is Boolean -> v.toString()
            else -> null
        }
        value?.let { "${quote(k)}:$it" }
    }.joinToString(",", "{", "}")

    /** Anything that isn't one flat object gives an empty map. */
    fun decode(s: String?): Map<String, Any> = runCatching { Parser(s!!).obj() }.getOrDefault(emptyMap())

    private fun quote(s: String) = buildString {
        append('"')
        s.forEach { c ->
            when {
                c == '"' || c == '\\' -> append('\\').append(c)
                c < ' ' -> append("\\u%04x".format(c.code))
                else -> append(c)
            }
        }
        append('"')
    }

    private class Parser(val s: String) {
        var i = 0

        fun obj(): Map<String, Any> {
            val out = LinkedHashMap<String, Any>()
            expect('{')
            if (peek() == '}') { i++; return out.also { end() } }
            while (true) {
                val k = str()
                expect(':')
                out[k] = value()
                when (next()) {
                    ',' -> continue
                    '}' -> return out.also { end() }
                    else -> error("bad")
                }
            }
        }

        fun value(): Any = when (peek()) {
            '"' -> str()
            't' -> word("true", true)
            'f' -> word("false", false)
            else -> {
                val start = i
                while (i < s.length && s[i] in "+-0123456789.eE") i++
                val n = s.substring(start, i)
                if (n.any { it in ".eE" }) n.toFloat() else n.toIntOrNull() ?: n.toLong()
            }
        }

        fun str(): String {
            expect('"')
            val b = StringBuilder()
            while (true) {
                when (val c = s[i++]) {
                    '"' -> return b.toString()
                    '\\' -> when (val e = s[i++]) {
                        'u' -> { b.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                        'n' -> b.append('\n')
                        't' -> b.append('\t')
                        else -> b.append(e)
                    }
                    else -> b.append(c)
                }
            }
        }

        fun word(w: String, v: Boolean): Boolean { check(s.startsWith(w, i)); i += w.length; return v }
        fun peek(): Char { skip(); return s[i] }
        fun next(): Char { skip(); return s[i++] }
        fun expect(c: Char) = check(next() == c)
        fun end() { skip(); check(i == s.length) }
        fun skip() { while (i < s.length && s[i].isWhitespace()) i++ }
    }
}
