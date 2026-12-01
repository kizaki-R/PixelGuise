package com.kizakiworks.pixelguise.service

import android.content.Context
import com.kizakiworks.pixelguise.core.profile.ConfigKeys
import com.kizakiworks.pixelguise.core.profile.DeviceProfile
import com.kizakiworks.pixelguise.core.profile.FeatureCatalog
import com.kizakiworks.pixelguise.core.profile.ProfileBundle
import com.kizakiworks.pixelguise.core.profile.ProfileParser
import com.kizakiworks.pixelguise.core.profile.ProfileValidator
import com.kizakiworks.pixelguise.core.profile.ValidationIssue
import java.io.File

sealed interface ProfileImportResult {
    data class Success(
        val mergedProfiles: List<DeviceProfile>,
        val importedCount: Int,
    ) : ProfileImportResult

    data class Failure(val error: ProfileImportError) : ProfileImportResult
}

sealed interface ProfileImportError {
    data object EmptyInput : ProfileImportError
    data object UnsupportedSchema : ProfileImportError
    data object InvalidJson : ProfileImportError
    data object NoProfiles : ProfileImportError
    data class ValidationFailed(val issues: List<ValidationIssue>) : ProfileImportError
    data object WriteFailed : ProfileImportError
}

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

    fun importUserProfilesJson(rawJson: String, catalog: FeatureCatalog): ProfileImportResult {
        if (rawJson.isBlank()) {
            return ProfileImportResult.Failure(ProfileImportError.EmptyInput)
        }
        val parsed = ProfileParser.parseBundleOrSingle(rawJson).getOrElse { err ->
            val msg = err.message.orEmpty()
            return if (msg.contains("Unsupported profiles schemaVersion", ignoreCase = true)) {
                ProfileImportResult.Failure(ProfileImportError.UnsupportedSchema)
            } else {
                ProfileImportResult.Failure(ProfileImportError.InvalidJson)
            }
        }
        if (parsed.isEmpty()) {
            return ProfileImportResult.Failure(ProfileImportError.NoProfiles)
        }

        val allIssues = parsed.flatMap { ProfileValidator.validateProfile(it, catalog).issues }
        if (allIssues.isNotEmpty()) {
            return ProfileImportResult.Failure(ProfileImportError.ValidationFailed(allIssues))
        }

        return runCatching {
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
            ProfileImportResult.Success(
                mergedProfiles = loadMergedProfiles(),
                importedCount = parsed.size,
            )
        }.getOrElse {
            ProfileImportResult.Failure(ProfileImportError.WriteFailed)
        }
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
