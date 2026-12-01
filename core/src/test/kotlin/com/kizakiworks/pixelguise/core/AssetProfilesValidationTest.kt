package com.kizakiworks.pixelguise.core

import com.kizakiworks.pixelguise.core.profile.ProfileParser
import com.kizakiworks.pixelguise.core.profile.ProfileValidator
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Validates the actual JSON assets shipped inside :app so invalid profile data fails CI immediately.
 */
class AssetProfilesValidationTest {
    private fun locateAssetsDir(): File {
        val candidates = listOf(
            File("../app/src/main/assets/profiles"),
            File("app/src/main/assets/profiles"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/assets/profiles from ${File(".").absolutePath}")
    }

    @Test
    fun bundledCatalogAndProfilesAreStrictlyValid() {
        val dir = locateAssetsDir()
        val catalogFile = File(dir, "catalog.json")
        val profilesFile = File(dir, "profiles.json")

        val catalog = ProfileParser.parseCatalog(catalogFile.readText()).getOrThrow()
        val catalogResult = ProfileValidator.validateCatalog(catalog)
        assertTrue("catalog.json invalid: ${catalogResult.issues}", catalogResult.isValid)

        val bundle = ProfileParser.parseProfiles(profilesFile.readText()).getOrThrow()
        val bundleResult = ProfileValidator.validateBundle(bundle, catalog)
        assertTrue("profiles.json invalid: ${bundleResult.issues}", bundleResult.isValid)
        assertTrue("profiles.json must not be empty", bundle.profiles.isNotEmpty())
    }
}
