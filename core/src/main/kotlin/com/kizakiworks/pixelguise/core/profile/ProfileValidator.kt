package com.kizakiworks.pixelguise.core.profile

enum class ValidationCode {
    UNSUPPORTED_SCHEMA,
    INVALID_ID,
    DUPLICATE_ID,
    BLANK_FIELD,
    MISSING_BUILD_FIELD,
    FORBIDDEN_VERSION_FIELD,
    MALFORMED_FINGERPRINT,
    FIELD_MISMATCH,
    DUPLICATE_FEATURE,
    UNKNOWN_FEATURE,
    OTHER,
}

data class ValidationIssue(
    val profileId: String?,
    val field: String,
    val message: String,
    val code: ValidationCode = ValidationCode.OTHER,
    val detail: String = "",
)

data class ValidationResult(
    val issues: List<ValidationIssue>,
) {
    val isValid: Boolean get() = issues.isEmpty()
}

object ProfileValidator {
    private val ID_REGEX = Regex("^[a-z0-9][a-z0-9-]{1,47}$")

    // Standard Android Build.FINGERPRINT format:
    // brand/product/device:release/id/incremental:type/tags
    private val FINGERPRINT_REGEX = Regex("^([^/:]+)/([^/:]+)/([^/:]+):([^/:]+)/([^/:]+)/([^/:]+):([^/:]+)/([^/:]+)$")

    private val REQUIRED_BUILD_FIELDS = listOf(
        "MANUFACTURER",
        "BRAND",
        "MODEL",
        "DEVICE",
        "PRODUCT",
        "FINGERPRINT",
    )

    private val FORBIDDEN_BUILD_FIELDS = setOf(
        "SDK_INT",
        "SDK",
        "VERSION.SDK_INT",
        "RELEASE",
        "VERSION.RELEASE",
    )

    private val FORBIDDEN_SYSPROPS = setOf(
        "ro.build.version.sdk",
        "ro.build.version.release",
        "ro.build.version.codename",
    )

    private val BUILD_TO_SYSPROP = mapOf(
        "MANUFACTURER" to "ro.product.manufacturer",
        "BRAND" to "ro.product.brand",
        "MODEL" to "ro.product.model",
        "DEVICE" to "ro.product.device",
        "PRODUCT" to "ro.product.name",
        "FINGERPRINT" to "ro.build.fingerprint",
    )

    fun validateCatalog(catalog: FeatureCatalog): ValidationResult {
        val issues = mutableListOf<ValidationIssue>()
        if (catalog.schemaVersion != ConfigKeys.SUPPORTED_SCHEMA_VERSION) {
            issues += ValidationIssue(null, "schemaVersion", "不支援的 schemaVersion: ${catalog.schemaVersion}")
        }
        val seen = HashSet<String>()
        catalog.features.forEachIndexed { idx, feature ->
            if (feature.name.isBlank()) {
                issues += ValidationIssue(null, "features[$idx].name", "旗標名稱不可為空")
            } else if (!seen.add(feature.name)) {
                issues += ValidationIssue(null, "features[$idx].name", "重複旗標: ${feature.name}")
            }
            if (feature.group.isBlank()) {
                issues += ValidationIssue(null, "features[$idx].group", "群組名稱不可為空")
            }
        }
        return ValidationResult(issues)
    }

    fun validateBundle(bundle: ProfileBundle, catalog: FeatureCatalog): ValidationResult {
        val issues = mutableListOf<ValidationIssue>()
        if (bundle.schemaVersion != ConfigKeys.SUPPORTED_SCHEMA_VERSION) {
            issues += ValidationIssue(null, "schemaVersion", "不支援的 schemaVersion: ${bundle.schemaVersion}")
        }
        val seenIds = HashSet<String>()
        for (profile in bundle.profiles) {
            if (!seenIds.add(profile.id)) {
                issues += ValidationIssue(profile.id, "id", "重複的機型 id: ${profile.id}")
            }
            issues += validateProfile(profile, catalog).issues
        }
        return ValidationResult(issues)
    }

    fun validateProfile(profile: DeviceProfile, catalog: FeatureCatalog): ValidationResult {
        val issues = mutableListOf<ValidationIssue>()
        val pid = profile.id

        if (!ID_REGEX.matches(pid)) {
            issues += ValidationIssue(pid, "id", "機型 id 須為 2–48 字元的小寫英數或連字號: '$pid'", ValidationCode.INVALID_ID, pid)
        }
        if (profile.displayName.isBlank()) {
            issues += ValidationIssue(pid, "displayName", "displayName 不可為空", ValidationCode.BLANK_FIELD, "displayName")
        }

        // Required Build fields
        for (key in REQUIRED_BUILD_FIELDS) {
            val value = profile.build[key]
            if (value.isNullOrBlank()) {
                issues += ValidationIssue(pid, "build.$key", "缺少必要 Build 欄位: $key", ValidationCode.MISSING_BUILD_FIELD, key)
            }
        }

        // Forbidden Build fields (never spoof SDK_INT)
        for (key in profile.build.keys) {
            if (key.uppercase() in FORBIDDEN_BUILD_FIELDS) {
                issues += ValidationIssue(pid, "build.$key", "禁止偽造版本欄位: $key", ValidationCode.FORBIDDEN_VERSION_FIELD, key)
            }
        }

        // Fingerprint syntax & consistency
        val fp = profile.build["FINGERPRINT"]
        if (!fp.isNullOrBlank()) {
            val match = FINGERPRINT_REGEX.matchEntire(fp)
            if (match == null) {
                issues += ValidationIssue(
                    pid,
                    "build.FINGERPRINT",
                    "FINGERPRINT 格式錯誤，應為 brand/product/device:release/id/incremental:type/tags",
                    ValidationCode.MALFORMED_FINGERPRINT,
                    "FINGERPRINT",
                )
            } else {
                val (fpBrand, fpProduct, fpDevice) = match.destructured
                val brand = profile.build["BRAND"]
                val product = profile.build["PRODUCT"]
                val device = profile.build["DEVICE"]
                if (brand != null && brand != fpBrand) {
                    issues += ValidationIssue(pid, "build.FINGERPRINT", "FINGERPRINT brand($fpBrand) 與 build.BRAND($brand) 不一致", ValidationCode.FIELD_MISMATCH, "FINGERPRINT / BRAND")
                }
                if (product != null && product != fpProduct) {
                    issues += ValidationIssue(pid, "build.FINGERPRINT", "FINGERPRINT product($fpProduct) 與 build.PRODUCT($product) 不一致", ValidationCode.FIELD_MISMATCH, "FINGERPRINT / PRODUCT")
                }
                if (device != null && device != fpDevice) {
                    issues += ValidationIssue(pid, "build.FINGERPRINT", "FINGERPRINT device($fpDevice) 與 build.DEVICE($device) 不一致", ValidationCode.FIELD_MISMATCH, "FINGERPRINT / DEVICE")
                }
            }
        }

        // SystemProperties checks
        for ((propKey, propVal) in profile.systemProps) {
            if (propKey in FORBIDDEN_SYSPROPS) {
                issues += ValidationIssue(pid, "systemProps.$propKey", "禁止偽造系統版本屬性: $propKey", ValidationCode.FORBIDDEN_VERSION_FIELD, propKey)
            }
            if (propVal.isBlank()) {
                issues += ValidationIssue(pid, "systemProps.$propKey", "屬性值不可為空: $propKey", ValidationCode.BLANK_FIELD, propKey)
            }
        }

        for ((buildKey, propKey) in BUILD_TO_SYSPROP) {
            val bVal = profile.build[buildKey]
            val pVal = profile.systemProps[propKey]
            if (bVal != null && pVal != null && bVal != pVal) {
                issues += ValidationIssue(
                    pid,
                    "systemProps.$propKey",
                    "$propKey($pVal) 與 build.$buildKey($bVal) 不一致",
                    ValidationCode.FIELD_MISMATCH,
                    "$propKey / build.$buildKey",
                )
            }
        }

        // Feature catalog membership & duplicates
        val knownFeatures = catalog.featureNames()
        val seenEnable = HashSet<String>()
        for (feature in profile.features.enable) {
            if (!seenEnable.add(feature)) {
                issues += ValidationIssue(pid, "features.enable", "重複的啟用旗標: $feature", ValidationCode.DUPLICATE_FEATURE, feature)
            }
            if (feature !in knownFeatures) {
                issues += ValidationIssue(pid, "features.enable", "旗標不存在於 catalog.json: $feature", ValidationCode.UNKNOWN_FEATURE, feature)
            }
        }

        return ValidationResult(issues)
    }
}
