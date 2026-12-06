package app.mnemosyne.coursepackage

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * One step that upgrades a package document from [from] to [to], operating on the raw
 * JSON tree before it is decoded into the model.
 */
interface PackageMigration {
    val from: FormatVersion
    val to: FormatVersion
    fun migrate(document: JsonObject): JsonObject
}

sealed interface MigrationOutcome {
    /** The document is at [version] (possibly after migration) and can be decoded. */
    data class Ready(
        val document: JsonObject,
        val version: FormatVersion,
        val appliedSteps: List<String>,
        /** True when the package is a newer minor version than this build supports. */
        val newerMinor: Boolean,
    ) : MigrationOutcome

    data class Unsupported(val code: String, val message: String) : MigrationOutcome
}

/**
 * Brings older documents up to [target]. Format 1.0 is the first public version, so the
 * registry is empty today; the chain exists so later versions can keep reading old packages.
 */
class PackageMigrator(
    private val migrations: List<PackageMigration> = emptyList(),
    private val target: FormatVersion = PackageFormat.CURRENT_VERSION,
) {
    fun migrate(document: JsonObject): MigrationOutcome {
        val declared = (document["formatVersion"] as? JsonPrimitive)?.contentOrNull
            ?: return MigrationOutcome.Unsupported(
                "format.version.missing",
                "O campo \"formatVersion\" está ausente. Use, por exemplo, \"formatVersion\": \"${PackageFormat.CURRENT_VERSION}\".",
            )
        var version = FormatVersion.parse(declared)
            ?: return MigrationOutcome.Unsupported(
                "format.version.invalid",
                "\"formatVersion\" deve ter a forma MAIOR.MENOR (ex.: \"1.0\"); recebido \"$declared\".",
            )

        if (version.major > target.major) {
            return MigrationOutcome.Unsupported(
                "format.version.newer",
                "Este pacote usa o formato $version, mais novo do que esta versão do Mnemosyne entende ($target). Atualize o aplicativo.",
            )
        }

        var doc = document
        val applied = mutableListOf<String>()
        while (version < target) {
            val step = migrations.firstOrNull { it.from == version }
                ?: if (version.major == target.major) {
                    // Older minor of the same major: minor versions are additive, nothing to do.
                    break
                } else {
                    return MigrationOutcome.Unsupported(
                        "format.version.unsupported",
                        "O formato $version não é mais suportado e não há migração disponível.",
                    )
                }
            doc = step.migrate(doc)
            applied += "${step.from} → ${step.to}"
            version = step.to
            val written = doc["formatVersion"]?.jsonPrimitive?.contentOrNull
            check(written == version.toString()) { "Migration ${step.from}->${step.to} must update formatVersion" }
        }

        val newerMinor = version.major == target.major && version.minor > target.minor
        return MigrationOutcome.Ready(doc, version, applied, newerMinor)
    }
}
