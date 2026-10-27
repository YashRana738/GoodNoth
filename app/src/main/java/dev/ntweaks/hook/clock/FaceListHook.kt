package dev.ntweaks.hook.clock

import dev.ntweaks.clock.FaceList
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Field
import java.lang.reflect.Modifier

/** Adds hidden Nothing faces and NTweaks faces to the provider's list (lock screen registry and picker). */
object FaceListHook {
    fun install(m: XposedModule, env: ClockEnv) {
        val getClocks = env.provider.getDeclaredMethod("getClocks")
        m.hook(getClocks).intercept { chain ->
            val list = chain.proceed() as List<*>
            val template = list.firstOrNull() ?: return@intercept list
            ArrayList<Any?>(list).apply {
                FaceList.missing(list.map { it?.let(::stringField) }).forEach { add(newLike(template, it)) }
            }
        }
    }
}

private fun instanceFields(c: Class<*>): List<Field> =
    c.declaredFields.filter { !Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }

/** The clock ID held by a settings or metadata object: its first non-null String field. Works on obfuscated copies. */
fun stringField(o: Any): String? =
    instanceFields(o.javaClass).firstNotNullOfOrNull { f -> if (f.type == String::class.java) f.get(o) as String? else null }

/** A copy of [template] (e.g. ClockMetadata) with its ID replaced. Copies fields instead of guessing constructor order. */
fun newLike(template: Any, id: String): Any {
    val c = template.javaClass
    val idField = instanceFields(c).first { it.type == String::class.java && it.get(template) != null }
    val ctor = c.declaredConstructors.minBy { it.parameterCount }.apply { isAccessible = true }
    val copy = ctor.newInstance(*ctor.parameterTypes.map(::placeholder).toTypedArray())
    instanceFields(c).forEach { f -> f.set(copy, if (f == idField) id else f.get(template)) }
    return copy
}

private fun placeholder(t: Class<*>): Any? = when (t) {
    String::class.java -> ""
    java.lang.Boolean.TYPE -> false
    java.lang.Integer.TYPE -> 0
    java.lang.Long.TYPE -> 0L
    java.lang.Float.TYPE -> 0f
    else -> null
}
