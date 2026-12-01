package com.kizakiworks.pixelguise.service

import android.content.Context
import com.kizakiworks.pixelguise.core.profile.ConfigKeys
import com.kizakiworks.pixelguise.core.profile.DeviceProfile
import com.kizakiworks.pixelguise.core.profile.FeatureCatalog
import com.kizakiworks.pixelguise.core.profile.ProfileBundle
import com.kizakiworks.pixelguise.core.profile.ProfileParser
import com.kizakiworks.pixelguise.core.profile.ProfileValidator
import java.io.File

class ProfileRepository(private val context: Context) {
    private val localUserFile: File = File(context.filesDir, ConfigKeys.REMOTE_USER_PROFILES_FILE)

    fun loadCatalog(): FeatureCatalog {
        val raw = context.assets.open("profiles/catalog.json").bufferedReader().use { it.readText() }
        return ProfileParser.parseCatalog(raw).getOrThrow()
    }

    fun loadBuiltInProfiles(): List<DeviceProfile> {
        val raw = context.assets.open("profiles/profiles.json").bufferedReader().use { it.readText() }
        return ProfileParser.parseProfiles(raw).getOrThrow().profiles
    }

    fun loadUserProfiles(): List<DeviceProfile> {
        val remoteRaw = ServiceRepo.readRemoteFile(ConfigKeys.REMOTE_USER_PROFILES_FILE)
        val raw = remoteRaw ?: localUserFile.takeIf { it.exists() }?.readText()
        if (raw.isNullOrBlank()) return emptyList()
        return ProfileParser.parseProfiles(raw).getOrNull()?.profiles.orEmpty()
    }

    fun loadMergedProfiles(): List<DeviceProfile> =
        ProfileParser.mergeProfiles(loadBuiltInProfiles(), loadUserProfiles())

    fun importUserProfilesJson(rawJson: String, catalog: FeatureCatalog): Result<List<DeviceProfile>> {
        val parsed = ProfileParser.parseBundleOrSingle(rawJson).getOrElse {
            return Result.failure(IllegalArgumentException("JSON 解析失敗：${it.message}"))
        }
        if (parsed.isEmpty()) {
            return Result.failure(IllegalArgumentException("JSON 中未包含任何機型"))
        }

        val allIssues = parsed.flatMap { ProfileValidator.validateProfile(it, catalog).issues }
        if (allIssues.isNotEmpty()) {
            val detail = allIssues.joinToString("\n") { "[${it.profileId ?: "-"}] ${it.field}: ${it.message}" }
            return Result.failure(IllegalArgumentException("驗證失敗：\n$detail"))
        }

        val updatedUser = ProfileParser.mergeProfiles(loadUserProfiles(), parsed)
        val encoded = ProfileParser.encodeBundle(
            ProfileBundle(
                schemaVersion = ConfigKeys.SUPPORTED_SCHEMA_VERSION,
                profiles = updatedUser,
            ),
            pretty = true,
        )
        localUserFile.writeText(encoded)
        ServiceRepo.writeRemoteFile(ConfigKeys.REMOTE_USER_PROFILES_FILE, encoded)
        return Result.success(loadMergedProfiles())
    }

    fun exportAllProfilesJson(): String {
        val merged = loadMergedProfiles()
        return ProfileParser.encodeBundle(
            ProfileBundle(
                schemaVersion = ConfigKeys.SUPPORTED_SCHEMA_VERSION,
                profiles = merged,
            ),
            pretty = true,
        )
    }
}
