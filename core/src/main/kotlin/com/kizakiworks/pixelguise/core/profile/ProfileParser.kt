package com.kizakiworks.pixelguise.core.profile

import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object ProfileParser {
    val json: Json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    val compactJson: Json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    fun parseCatalog(raw: String): Result<FeatureCatalog> = runCatching {
        val parsed = json.decodeFromString<FeatureCatalog>(raw)
        require(parsed.schemaVersion == ConfigKeys.SUPPORTED_SCHEMA_VERSION) {
            "Unsupported catalog schemaVersion=${parsed.schemaVersion}"
        }
        parsed
    }

    fun parseProfiles(raw: String): Result<ProfileBundle> = runCatching {
        val parsed = json.decodeFromString<ProfileBundle>(raw)
        require(parsed.schemaVersion == ConfigKeys.SUPPORTED_SCHEMA_VERSION) {
            "Unsupported profiles schemaVersion=${parsed.schemaVersion}"
        }
        parsed
    }

    fun parseSingleProfile(raw: String): Result<DeviceProfile> = runCatching {
        json.decodeFromString<DeviceProfile>(raw)
    }

    fun encodeProfile(profile: DeviceProfile, pretty: Boolean = false): String =
        (if (pretty) json else compactJson).encodeToString(profile)

    fun encodeBundle(bundle: ProfileBundle, pretty: Boolean = true): String =
        (if (pretty) json else compactJson).encodeToString(bundle)

    fun encodeCatalog(catalog: FeatureCatalog, pretty: Boolean = true): String =
        (if (pretty) json else compactJson).encodeToString(catalog)

    /**
     * Merges built-in and user-defined profiles. User profiles override built-in ones with the same id.
     */
    fun mergeProfiles(builtIn: List<DeviceProfile>, userDefined: List<DeviceProfile>): List<DeviceProfile> {
        val map = LinkedHashMap<String, DeviceProfile>()
        for (p in builtIn) {
            map[p.id] = p
        }
        for (p in userDefined) {
            map[p.id] = p
        }
        return map.values.toList()
    }

    fun parseBundleOrSingle(raw: String): Result<List<DeviceProfile>> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Empty profile JSON"))
        }
        val asBundle = parseProfiles(trimmed)
        if (asBundle.isSuccess) {
            return Result.success(asBundle.getOrThrow().profiles)
        }
        val asSingle = parseSingleProfile(trimmed)
        if (asSingle.isSuccess) {
            return Result.success(listOf(asSingle.getOrThrow()))
        }
        val err = asBundle.exceptionOrNull() ?: asSingle.exceptionOrNull()
            ?: SerializationException("Failed to decode profile JSON")
        return Result.failure(err)
    }
}
