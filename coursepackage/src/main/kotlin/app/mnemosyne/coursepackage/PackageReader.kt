package app.mnemosyne.coursepackage

import app.mnemosyne.coursepackage.model.CoursePackage
import app.mnemosyne.coursepackage.security.ImageHeaders
import app.mnemosyne.coursepackage.security.JsonDepth
import app.mnemosyne.coursepackage.security.SafePaths
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile

/**
 * Reads a package from an untrusted file. Accepts:
 *  - a `.mnemosyne` ZIP archive with `course.json` and optional `assets/`; and
 *  - a bare `course.json` (no assets), which is the easiest thing for a chat AI to produce.
 *
 * Nothing is executed. Every limit in [PackageLimits] is enforced on bytes actually read,
 * never on sizes declared by the archive.
 */
class PackageReader(
    private val limits: PackageLimits = PackageLimits(),
    private val migrator: PackageMigrator = PackageMigrator(),
    private val validator: PackageValidator = PackageValidator(),
) {

    sealed interface Result {
        val issues: List<Issue>

        data class Success(
            val course: CoursePackage,
            /** Relative asset paths (e.g. `assets/a.png`) written to the target directory. */
            val assets: Set<String>,
            override val issues: List<Issue>,
            val appliedMigrations: List<String>,
        ) : Result

        data class Failure(override val issues: List<Issue>) : Result
    }

    private class Abort(val issue: Issue) : Exception(issue.message)

    private fun abort(code: String, message: String, path: String = "pacote"): Nothing =
        throw Abort(Issue(Severity.ERROR, code, path, message))

    /**
     * @param file the package, already copied to private storage
     * @param assetsDir directory where validated assets are written; created if needed.
     *   Pass a fresh, empty directory: the caller moves it into place only on success.
     */
    fun read(file: File, assetsDir: File): Result {
        val collector = IssueCollector()
        return try {
            if (!file.isFile) abort("io.missing", "Arquivo não encontrado.")
            if (file.length() > limits.maxPackageBytes) {
                abort("limit.package_size", "O pacote tem ${file.length() / (1024 * 1024)} MB; o limite é ${limits.maxPackageBytes / (1024 * 1024)} MB.")
            }
            val head = file.inputStream().use { input ->
                // readNBytes() is unavailable before Android API 33.
                val buf = ByteArray(8)
                var n = 0
                while (n < buf.size) {
                    val r = input.read(buf, n, buf.size - n)
                    if (r < 0) break
                    n += r
                }
                buf.copyOf(n)
            }
            when {
                head.size >= 4 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() && head[2] == 3.toByte() && head[3] == 4.toByte() ->
                    readZip(file, assetsDir, collector)
                looksLikeJson(head) -> {
                    if (file.length() > limits.maxCourseJsonBytes) abort("limit.json_size", "course.json excede ${limits.maxCourseJsonBytes / (1024 * 1024)} MB.")
                    val text = file.readBytes().toString(Charsets.UTF_8)
                    decodeAndValidate(text, assets = null, collector)
                }
                else -> abort(
                    "format.unknown",
                    "Formato não reconhecido. Importe um arquivo .mnemosyne (ZIP) ou um course.json.",
                )
            }
        } catch (a: Abort) {
            collector.addAll(listOf(a.issue))
            Result.Failure(collector.issues)
        } catch (e: ZipException) {
            Result.Failure(collector.issues + Issue(Severity.ERROR, "zip.corrupt", "pacote", "O arquivo ZIP está corrompido ou é inválido (${e.message})."))
        } catch (e: IOException) {
            Result.Failure(collector.issues + Issue(Severity.ERROR, "io.error", "pacote", "Falha de leitura: ${e.message}"))
        }
    }

    private fun looksLikeJson(head: ByteArray): Boolean {
        var i = 0
        // UTF-8 BOM
        if (head.size >= 3 && head[0] == 0xEF.toByte() && head[1] == 0xBB.toByte() && head[2] == 0xBF.toByte()) i = 3
        while (i < head.size && head[i].toInt().toChar().isWhitespace()) i++
        return i < head.size && head[i] == '{'.code.toByte()
    }

    private fun readZip(file: File, assetsDir: File, collector: IssueCollector): Result {
        ZipFile(file).use { zip ->
            val entries = mutableListOf<Pair<String, ZipEntry>>()
            val seen = HashSet<String>()
            var count = 0
            for (entry in zip.entries()) {
                count++
                if (count > limits.maxEntries) abort("limit.entries", "O pacote tem mais de ${limits.maxEntries} arquivos.")
                val rawName = entry.name
                if (SafePaths.isIgnorableJunk(rawName)) continue
                val name = SafePaths.normalize(rawName, limits.maxPathLength)
                    ?: abort("zip.unsafe_path", "Caminho inseguro ou inválido no pacote: \"${rawName.take(120)}\". Use apenas letras, dígitos, '.', '_' e '-'.", rawName.take(120))
                if (entry.isDirectory) continue
                if (!seen.add(name.lowercase())) abort("zip.duplicate", "Arquivo duplicado no pacote: \"$name\".", name)
                entries += name to entry
            }

            // Accept archives made by zipping a folder: a single top-level directory holding course.json.
            val names = entries.map { it.first }.toSet()
            val prefix = when {
                PackageFormat.COURSE_FILE in names -> ""
                else -> {
                    val tops = names.map { it.substringBefore('/', "") }.toSet()
                    val top = tops.singleOrNull()
                    if (!top.isNullOrEmpty() && "$top/${PackageFormat.COURSE_FILE}" in names) "$top/"
                    else abort("zip.no_course", "O pacote não contém course.json na raiz.")
                }
            }

            var total = 0L
            var courseJson: String? = null
            val assets = mutableSetOf<String>()
            val canonicalRoot = assetsDir.canonicalFile

            for ((fullName, entry) in entries) {
                if (!fullName.startsWith(prefix)) {
                    collector.warning("zip.ignored", fullName, "Arquivo fora da pasta do curso ignorado.")
                    continue
                }
                val name = fullName.removePrefix(prefix)
                when {
                    name == PackageFormat.COURSE_FILE -> {
                        val bytes = readBounded(zip, entry, limits.maxCourseJsonBytes, name)
                        total += bytes.size
                        courseJson = bytes.toString(Charsets.UTF_8)
                    }
                    name.startsWith(PackageFormat.ASSETS_DIR) -> {
                        val ext = SafePaths.extensionOf(name)
                        val expected = ImageHeaders.expectedType(ext)
                        if (ext !in SafePaths.allowedAssetExtensions || expected == null) {
                            collector.warning("asset.ignored_type", name, "Tipo de arquivo não permitido ignorado (aceitos: png, jpg, webp).")
                            continue
                        }
                        val bytes = readBounded(zip, entry, limits.maxAssetBytes, name)
                        total += bytes.size
                        if (total > limits.maxTotalUncompressedBytes) abort("limit.total_size", "O conteúdo descompactado excede ${limits.maxTotalUncompressedBytes / (1024 * 1024)} MB.")
                        val info = ImageHeaders.inspect(bytes)
                        when {
                            info == null || info.type != expected ->
                                collector.error("asset.content", name, "O arquivo não é uma imagem ${ext.uppercase()} válida.")
                            info.width > limits.maxImageDimension || info.height > limits.maxImageDimension ||
                                info.width.toLong() * info.height > limits.maxImagePixels ->
                                collector.error("asset.dimensions", name, "Imagem grande demais (${info.width}×${info.height}); máximo ${limits.maxImageDimension} px por lado.")
                            else -> {
                                val target = File(canonicalRoot, name).canonicalFile
                                // Defence in depth against path traversal, on top of SafePaths.
                                if (!target.path.startsWith(canonicalRoot.path + File.separator)) {
                                    abort("zip.unsafe_path", "Caminho inseguro: \"$name\".", name)
                                }
                                target.parentFile?.mkdirs()
                                target.writeBytes(bytes)
                                assets += name
                            }
                        }
                    }
                    else -> collector.warning("zip.ignored", name, "Arquivo não reconhecido ignorado.")
                }
            }

            val json = courseJson ?: abort("zip.no_course", "O pacote não contém course.json.")
            return decodeAndValidate(json, assets, collector)
        }
    }

    private fun readBounded(zip: ZipFile, entry: ZipEntry, max: Long, name: String): ByteArray {
        val declared = entry.size
        if (declared > max) abort("limit.entry_size", "\"$name\" excede o limite de ${max / (1024 * 1024)} MB.", name)
        zip.getInputStream(entry).use { input ->
            val bytes = readUpTo(input, max) ?: abort("limit.entry_size", "\"$name\" excede o limite de ${max / (1024 * 1024)} MB.", name)
            val compressed = entry.compressedSize
            if (compressed > 0 && bytes.size > 1_048_576 && bytes.size / compressed > limits.maxCompressionRatio) {
                abort("zip.bomb", "\"$name\" tem taxa de compressão suspeita (possível bomba de descompressão).", name)
            }
            return bytes
        }
    }

    /** Reads at most [max] bytes; returns null if the stream holds more. */
    private fun readUpTo(input: InputStream, max: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > max) return null
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    private fun decodeAndValidate(text: String, assets: Set<String>?, collector: IssueCollector): Result {
        val clean = text.removePrefix("﻿")
        val depth = JsonDepth.maxDepth(clean)
        if (depth > limits.maxJsonDepth) abort("json.depth", "course.json tem aninhamento excessivo ($depth níveis).", "course.json")

        val tree = try {
            PackageFormat.strictJson.parseToJsonElement(clean)
        } catch (e: SerializationException) {
            abort("json.syntax", "course.json não é um JSON válido: ${ErrorMessages.syntax(e)}", "course.json")
        }
        val root = tree as? JsonObject ?: abort("json.root", "course.json deve conter um objeto JSON.", "course.json")

        val migrated = when (val outcome = migrator.migrate(root)) {
            is MigrationOutcome.Unsupported -> abort(outcome.code, outcome.message, "\$.formatVersion")
            is MigrationOutcome.Ready -> outcome
        }
        val json: Json = if (migrated.newerMinor) {
            collector.warning(
                "format.newer_minor", "\$.formatVersion",
                "Pacote no formato ${migrated.version}, mais novo que o deste aplicativo (${PackageFormat.CURRENT_VERSION}). Campos desconhecidos serão ignorados.",
            )
            PackageFormat.forwardCompatibleJson
        } else {
            PackageFormat.strictJson
        }

        val course = try {
            json.decodeFromJsonElement(CoursePackage.serializer(), migrated.document)
        } catch (e: SerializationException) {
            abort("json.structure", ErrorMessages.structure(e), ErrorMessages.path(e) ?: "course.json")
        } catch (e: IllegalArgumentException) {
            abort("json.structure", ErrorMessages.structure(e), ErrorMessages.path(e) ?: "course.json")
        }

        collector.addAll(validator.validate(course, assets))
        return if (collector.hasErrors) Result.Failure(collector.issues)
        else Result.Success(course, assets ?: emptySet(), collector.issues, migrated.appliedSteps)
    }
}

/** Turns kotlinx.serialization messages into explanations a non-programmer can act on. */
internal object ErrorMessages {
    private val PATH = Regex("""at path:? (\$[^\s,]*)""")
    private val MISSING = Regex("""Fields? \[([^\]]+)] (?:is|are) required""")
    private val UNKNOWN_KEY = Regex("""unknown key '([^']+)'""", RegexOption.IGNORE_CASE)
    private val SUBCLASS = Regex("""(?:subclass|class discriminator) '([^']+)'.*?scope of '([^']+)'""", RegexOption.DOT_MATCHES_ALL)
    private val ENUM = Regex("""does not contain element with name '([^']+)'""")

    fun path(e: Exception): String? = e.message?.let { PATH.find(it)?.groupValues?.get(1) }

    fun syntax(e: Exception): String = e.message?.lineSequence()?.firstOrNull()?.take(300) ?: "erro de sintaxe"

    fun structure(e: Exception): String {
        val msg = e.message ?: return "Estrutura inválida."
        val where = path(e)?.let { " em $it" } ?: ""
        MISSING.find(msg)?.let { return "Campo obrigatório ausente$where: ${it.groupValues[1]}." }
        UNKNOWN_KEY.find(msg)?.let { return "Campo desconhecido \"${it.groupValues[1]}\"$where. Verifique a grafia; campos não documentados não são aceitos." }
        SUBCLASS.find(msg)?.let {
            val kind = it.groupValues[2].substringAfterLast('.')
            return "Tipo desconhecido \"${it.groupValues[1]}\"$where (em $kind). Use apenas os tipos documentados na especificação."
        }
        ENUM.find(msg)?.let { return "Valor não permitido \"${it.groupValues[1]}\"$where." }
        if (msg.contains("Expected", ignoreCase = true)) return "Tipo de valor incorreto$where: ${msg.lineSequence().first().take(200)}"
        return "Estrutura inválida$where: ${msg.lineSequence().first().take(300)}"
    }
}
