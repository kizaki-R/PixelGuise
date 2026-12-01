package com.kizakiworks.pixelguise.hook.util

import java.lang.reflect.Field
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier

object Reflect {
    data class WriteOutcome(
        val previous: String?,
        val strategy: String,
    )

    fun findClassOrNull(name: String, classLoader: ClassLoader? = null): Class<*>? = runCatching {
        if (classLoader != null) {
            Class.forName(name, false, classLoader)
        } else {
            Class.forName(name)
        }
    }.getOrNull()

    fun findDeclaredMethodOrNull(
        clazz: Class<*>,
        methodName: String,
        vararg paramTypes: Class<*>,
    ): Method? = runCatching {
        clazz.getDeclaredMethod(methodName, *paramTypes).apply {
            isAccessible = true
        }
    }.getOrNull()

    fun getStaticFieldString(clazz: Class<*>, fieldName: String): Result<String?> = runCatching {
        val field = clazz.getDeclaredField(fieldName)
        field.isAccessible = true
        field.get(null)?.toString()
    }

    /**
     * Overwrites a static (including public static final) field on [clazz] and verifies readback.
     *
     * Strategy order:
     * 1. Direct reflection [Field.set]
     * 2. Clear [Modifier.FINAL] on `Field.accessFlags` / `Field.modifiers`, set, then restore
     * 3. `sun.misc.Unsafe` write using ART `Field.getOffset()` / `Field.offset` (or JVM `staticFieldBase`/`staticFieldOffset`)
     */
    fun setStaticFieldString(clazz: Class<*>, fieldName: String, value: String): Result<String?> =
        setStaticFieldStringDetailed(clazz, fieldName, value).map { it.previous }

    fun setStaticFieldStringDetailed(
        clazz: Class<*>,
        fieldName: String,
        value: String,
    ): Result<WriteOutcome> = runCatching {
        val field: Field = clazz.getDeclaredField(fieldName)
        field.isAccessible = true
        val previous = field.get(null)?.toString()

        val errors = mutableListOf<String>()

        // Strategy 1: direct reflection
        val directErr = runCatching { field.set(null, value) }.exceptionOrNull()
        if (directErr == null && readbackMatches(field, value)) {
            return@runCatching WriteOutcome(previous = previous, strategy = "direct")
        }
        directErr?.let { errors += "direct(${formatErr(it)})" }

        // Strategy 2: clear FINAL bit on Field.accessFlags (older ART) or Field.modifiers (older JVM)
        for (metaFieldName in listOf("accessFlags", "modifiers")) {
            val stratErr = runCatching {
                val metaField = Field::class.java.getDeclaredField(metaFieldName)
                metaField.isAccessible = true
                val origFlags = metaField.getInt(field)
                metaField.setInt(field, origFlags and Modifier.FINAL.inv())
                try {
                    field.set(null, value)
                } finally {
                    metaField.setInt(field, origFlags)
                }
            }.exceptionOrNull()
            if (stratErr == null && readbackMatches(field, value)) {
                return@runCatching WriteOutcome(previous = previous, strategy = metaFieldName)
            }
            stratErr?.let { errors += "$metaFieldName(${formatErr(it)})" }
        }

        // Strategy 3: sun.misc.Unsafe (ART Field.offset / Field.getOffset or JVM staticFieldOffset)
        val unsafeErr = runCatching {
            writeViaUnsafe(field, value)
        }.exceptionOrNull()
        if (unsafeErr == null && readbackMatches(field, value)) {
            return@runCatching WriteOutcome(previous = previous, strategy = "unsafe")
        }
        unsafeErr?.let { errors += "unsafe(${formatErr(it)})" }

        val actual = field.get(null)?.toString()
        error(
            "Unable to write ${clazz.simpleName}.$fieldName (actual='$actual', expected='$value'): " +
                errors.joinToString("; "),
        )
    }

    private fun readbackMatches(field: Field, expected: String): Boolean =
        runCatching { field.get(null)?.toString() == expected }.getOrDefault(false)

    private fun formatErr(t: Throwable): String {
        val root = if (t is InvocationTargetException && t.targetException != null) t.targetException else t
        return "${root.javaClass.simpleName}: ${root.message}"
    }

    private fun writeViaUnsafe(field: Field, value: Any?) {
        val unsafeClass = Class.forName("sun.misc.Unsafe")
        val unsafeInstance = listOf("theUnsafe", "THE_ONE").firstNotNullOfOrNull { name ->
            runCatching {
                val f = unsafeClass.getDeclaredField(name)
                f.isAccessible = true
                f.get(null)
            }.getOrNull()
        } ?: error("sun.misc.Unsafe instance not found")

        val (base, offset) = resolveStaticBaseAndOffset(unsafeClass, unsafeInstance, field)

        val putMethod = findDeclaredMethodOrNull(
            unsafeClass,
            "putObjectVolatile",
            Any::class.java,
            Long::class.javaPrimitiveType!!,
            Any::class.java,
        ) ?: unsafeClass.getDeclaredMethod(
            "putObject",
            Any::class.java,
            Long::class.javaPrimitiveType!!,
            Any::class.java,
        ).apply { isAccessible = true }

        putMethod.invoke(unsafeInstance, base, offset, value)
    }

    private fun resolveStaticBaseAndOffset(
        unsafeClass: Class<*>,
        unsafeInstance: Any,
        field: Field,
    ): Pair<Any, Long> {
        // Path A: OpenJDK Unsafe.staticFieldBase + staticFieldOffset
        val staticBaseMethod = findDeclaredMethodOrNull(unsafeClass, "staticFieldBase", Field::class.java)
        val staticOffsetMethod = findDeclaredMethodOrNull(unsafeClass, "staticFieldOffset", Field::class.java)
        if (staticBaseMethod != null && staticOffsetMethod != null) {
            val base = staticBaseMethod.invoke(unsafeInstance, field) ?: field.declaringClass
            val offset = staticOffsetMethod.invoke(unsafeInstance, field) as Long
            return base to offset
        }

        // Path B: Android ART Field.getOffset() method (returns exact byte offset inside declaringClass)
        val getOffsetMethod = findDeclaredMethodOrNull(Field::class.java, "getOffset")
        if (getOffsetMethod != null) {
            val offset = (getOffsetMethod.invoke(field) as Number).toLong()
            return field.declaringClass to offset
        }

        // Path C: Android ART private Field.offset int field
        val offsetField = runCatching {
            Field::class.java.getDeclaredField("offset").apply { isAccessible = true }
        }.getOrNull()
        if (offsetField != null) {
            val offset = offsetField.getInt(field).toLong()
            return field.declaringClass to offset
        }

        error("Could not resolve static field offset for ${field.declaringClass.name}.${field.name}")
    }
}
