package com.kizakiworks.pixelguise

import android.os.Build
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kizakiworks.pixelguise.service.ProfileRepository
import com.kizakiworks.pixelguise.core.profile.ProfileValidator
import com.kizakiworks.pixelguise.hook.hooks.BuildPatcher
import com.kizakiworks.pixelguise.hook.util.Reflect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real-device ART instrumentation tests verifying runtime capabilities on the connected Android device.
 */
@RunWith(AndroidJUnit4::class)
class Android17RuntimeCapabilitiesTest {
    private fun report(key: String, value: String) {
        val b = Bundle().apply { putString(key, value) }
        InstrumentationRegistry.getInstrumentation().sendStatus(2, b)
        println("PIXELGUISE_DEVICE_TEST|$key=$value")
    }

    @Test
    fun assetsLoadAndValidateOnRealDevice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = ProfileRepository(context)
        val catalog = repo.loadCatalog()
        val profiles = repo.loadBuiltInProfiles()

        val catalogRes = ProfileValidator.validateCatalog(catalog)
        assertTrue("Catalog issues: ${catalogRes.issues}", catalogRes.isValid)
        assertTrue("Expected built-in profiles", profiles.isNotEmpty())
        profiles.forEach { p ->
            val res = ProfileValidator.validateProfile(p, catalog)
            assertTrue("Profile ${p.id} issues: ${res.issues}", res.isValid)
        }
        report("assets", "sdk=${Build.VERSION.SDK_INT},catalog=${catalog.features.size},profiles=${profiles.size}")
    }

    @Test
    fun verifyArtStaticFinalAllSixBuildFieldsWriteAndRestore() {
        val originals = LinkedHashMap<String, String>()
        for (fieldName in BuildPatcher.PATCHABLE_FIELDS) {
            originals[fieldName] = Reflect.getStaticFieldString(Build::class.java, fieldName).getOrThrow()!!
        }

        val strategies = LinkedHashMap<String, String>()
        try {
            for (fieldName in BuildPatcher.PATCHABLE_FIELDS) {
                val sentinel = "PG_TEST_$fieldName"
                val outcome = Reflect.setStaticFieldStringDetailed(Build::class.java, fieldName, sentinel)
                assertTrue(
                    "ART SDK=${Build.VERSION.SDK_INT} rejected Build.$fieldName write: ${outcome.exceptionOrNull()}",
                    outcome.isSuccess,
                )
                strategies[fieldName] = outcome.getOrThrow().strategy
                val readback = Reflect.getStaticFieldString(Build::class.java, fieldName).getOrThrow()
                assertEquals(sentinel, readback)
            }
            // Verify direct Kotlin field access observes the overwritten static final fields
            assertEquals("PG_TEST_MODEL", Build.MODEL)
            assertEquals("PG_TEST_FINGERPRINT", Build.FINGERPRINT)
            report("build_write", "sdk=${Build.VERSION.SDK_INT},strategies=$strategies")
        } finally {
            for ((fieldName, orig) in originals) {
                Reflect.setStaticFieldString(Build::class.java, fieldName, orig)
            }
            assertEquals(originals["MODEL"], Build.MODEL)
            assertEquals(originals["FINGERPRINT"], Build.FINGERPRINT)
        }
    }

    @Test
    fun inspectSystemPropertiesHiddenApiAccessibility() {
        val spClass = Reflect.findClassOrNull("android.os.SystemProperties")
        assertNotNull("android.os.SystemProperties class should be resolvable", spClass)
        val getMethod = Reflect.findDeclaredMethodOrNull(
            spClass!!,
            "get",
            String::class.java,
            String::class.java,
        )
        val value = getMethod?.let {
            runCatching { it.invoke(null, "ro.product.model", "unknown") as? String }.getOrElse { "ERR:${it.javaClass.simpleName}" }
        }
        assertNotNull("SystemProperties.get(String,String) should be accessible on ART", getMethod)
        report("sysprop", "sdk=${Build.VERSION.SDK_INT},methodFound=${getMethod != null},ro.product.model=$value")
    }

    @Test
    fun inspectNativePixelFeatureFlagOnDevice() {
        val pm = InstrumentationRegistry.getInstrumentation().targetContext.packageManager
        val hasPixelExp = pm.hasSystemFeature("com.google.android.feature.PIXEL_EXPERIENCE")
        val hasPixel2016 = pm.hasSystemFeature("com.google.android.apps.photos.PIXEL_2016_PRELOAD")
        report("pm_features", "model=${Build.MODEL},sdk=${Build.VERSION.SDK_INT},PIXEL_EXPERIENCE=$hasPixelExp,PIXEL_2016_PRELOAD=$hasPixel2016")
    }
}
