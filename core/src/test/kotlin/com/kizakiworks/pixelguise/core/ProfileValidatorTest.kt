package com.kizakiworks.pixelguise.core

import com.kizakiworks.pixelguise.core.profile.CatalogFeature
import com.kizakiworks.pixelguise.core.profile.DeviceProfile
import com.kizakiworks.pixelguise.core.profile.FeatureCatalog
import com.kizakiworks.pixelguise.core.profile.FeatureSelection
import com.kizakiworks.pixelguise.core.profile.ProfileParser
import com.kizakiworks.pixelguise.core.profile.ProfileValidator
import com.kizakiworks.pixelguise.core.profile.ValidationCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileValidatorTest {
    private val sampleCatalog = FeatureCatalog(
        schemaVersion = 1,
        updated = "2026-11-30",
        features = listOf(
            CatalogFeature("com.google.android.feature.PIXEL_EXPERIENCE", "pixel-2016", 2016, "pixelify"),
            CatalogFeature("com.google.android.feature.PIXEL_2020_EXPERIENCE", "pixel-2020", 2020, "pixelify"),
        ),
    )

    private fun validProfile() = DeviceProfile(
        id = "pixel-2016",
        displayName = "Pixel (2016)",
        build = mapOf(
            "MANUFACTURER" to "Google",
            "BRAND" to "google",
            "MODEL" to "Pixel",
            "DEVICE" to "sailfish",
            "PRODUCT" to "sailfish",
            "FINGERPRINT" to "google/sailfish/sailfish:10/QP1A.191005.007.A3/5972272:user/release-keys",
        ),
        systemProps = mapOf(
            "ro.product.manufacturer" to "Google",
            "ro.product.brand" to "google",
            "ro.product.model" to "Pixel",
            "ro.product.device" to "sailfish",
            "ro.product.name" to "sailfish",
            "ro.build.fingerprint" to "google/sailfish/sailfish:10/QP1A.191005.007.A3/5972272:user/release-keys",
        ),
        features = FeatureSelection(
            enable = listOf("com.google.android.feature.PIXEL_EXPERIENCE"),
        ),
    )

    @Test
    fun validProfilePasses() {
        val result = ProfileValidator.validateProfile(validProfile(), sampleCatalog)
        assertTrue("Expected valid profile, got: ${result.issues}", result.isValid)
    }

    @Test
    fun rejectsSdkIntSpoofing() {
        val p = validProfile().copy(
            build = validProfile().build + ("SDK_INT" to "29"),
            systemProps = validProfile().systemProps + ("ro.build.version.sdk" to "29"),
        )
        val result = ProfileValidator.validateProfile(p, sampleCatalog)
        assertFalse(result.isValid)
        assertTrue(result.issues.any { it.field == "build.SDK_INT" })
        assertTrue(result.issues.any { it.field == "systemProps.ro.build.version.sdk" })
    }

    @Test
    fun rejectsMismatchedFingerprintAndSysProp() {
        val p = validProfile().copy(
            build = validProfile().build + ("MODEL" to "Pixel XL"),
            systemProps = validProfile().systemProps + ("ro.product.model" to "Pixel"),
        )
        val result = ProfileValidator.validateProfile(p, sampleCatalog)
        assertFalse(result.isValid)
        assertTrue(result.issues.any { it.field == "systemProps.ro.product.model" })
    }

    @Test
    fun rejectsMalformedFingerprint() {
        val p = validProfile().copy(
            build = validProfile().build + ("FINGERPRINT" to "not-a-valid-fingerprint"),
        )
        val result = ProfileValidator.validateProfile(p, sampleCatalog)
        assertFalse(result.isValid)
        assertTrue(result.issues.any { it.field == "build.FINGERPRINT" })
    }

    @Test
    fun rejectsUnknownFeatureFlag() {
        val p = validProfile().copy(
            features = FeatureSelection(enable = listOf("com.example.UNKNOWN_FLAG")),
        )
        val result = ProfileValidator.validateProfile(p, sampleCatalog)
        assertFalse(result.isValid)
        assertTrue(result.issues.any { it.field == "features.enable" })
    }

    @Test
    fun rejectsUnsupportedSchemaVersion() {
        val raw = """{"schemaVersion": 99, "updated": "2026-11-30", "features": []}"""
        assertTrue(ProfileParser.parseCatalog(raw).isFailure)
    }

    @Test
    fun mergeProfilesOverridesBuiltInById() {
        val builtIn = listOf(validProfile())
        val custom = listOf(validProfile().copy(displayName = "Pixel Custom"))
        val merged = ProfileParser.mergeProfiles(builtIn, custom)
        assertEquals(1, merged.size)
        assertEquals("Pixel Custom", merged.first().displayName)
    }

    @Test
    fun emitsStructuredValidationCodesForLocalization() {
        val bad = validProfile().copy(
            id = "BAD_ID",
            build = validProfile().build + ("SDK_INT" to "34") + ("FINGERPRINT" to "broken"),
            features = FeatureSelection(enable = listOf("com.example.UNKNOWN")),
        )
        val codes = ProfileValidator.validateProfile(bad, sampleCatalog).issues.map { it.code }.toSet()
        assertTrue(ValidationCode.INVALID_ID in codes)
        assertTrue(ValidationCode.FORBIDDEN_VERSION_FIELD in codes)
        assertTrue(ValidationCode.MALFORMED_FINGERPRINT in codes)
        assertTrue(ValidationCode.UNKNOWN_FEATURE in codes)
    }
}
