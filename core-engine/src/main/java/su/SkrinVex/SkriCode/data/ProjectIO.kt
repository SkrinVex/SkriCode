package su.SkrinVex.SkriCode.data

import android.content.Context
import android.net.Uri
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val FORMAT_VERSION = 2
private const val PROJECT_JSON_ENTRY = "project.json"
private const val SPRITES_DIR = "sprites/"
private const val SOUNDS_DIR = "sounds/"

@Serializable
data class ExportEnvelope(
    val formatVersion: Int = FORMAT_VERSION,
    val appVersion: String = "2.3",
    val project: ScriptProject
)

object ProjectIO {
    fun export(ctx: Context, project: ScriptProject, uri: Uri) {
        ctx.contentResolver.openOutputStream(uri)?.use { out -> exportTo(ctx, project, out) }
            ?: error("Не удалось открыть файл для записи")
    }

    /** Пишет архив проекта (project.json + sprites/ + sounds/) в [out]. Поток не закрывается. */
    fun exportTo(ctx: Context, project: ScriptProject, out: java.io.OutputStream) {
        val zip = ZipOutputStream(out.buffered())

        // project.json
        val json = ProjectJson.json.encodeToString(
            ExportEnvelope.serializer(),
            ExportEnvelope(project = project.copy(schemaVersion = ProjectMigrations.CURRENT_VERSION))
        )
        zip.putNextEntry(ZipEntry(PROJECT_JSON_ENTRY))
        zip.write(json.toByteArray(Charsets.UTF_8))
        zip.closeEntry()

        // sprites/
        val spritesDir = SpriteRepository.spritesDir(ctx, project.id)
        project.sprites.orEmpty().forEach { sprite ->
            val file = File(spritesDir, sprite.fileName)
            if (file.exists()) {
                zip.putNextEntry(ZipEntry("$SPRITES_DIR${sprite.fileName}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }

        // sounds/
        val soundsDir = SoundRepository.soundsDir(ctx, project.id)
        project.sounds.orEmpty().forEach { sound ->
            val file = File(soundsDir, sound.fileName)
            if (file.exists()) {
                zip.putNextEntry(ZipEntry("$SOUNDS_DIR${sound.fileName}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }

        zip.finish()
        zip.flush()
    }

    fun import(ctx: Context, uri: Uri): ScriptProject {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw ImportException("Не удалось прочитать файл")
        return importBytes(ctx, bytes)
    }

    /** Импорт из содержимого файла: ZIP-архив нового формата или legacy JSON. */
    fun importBytes(ctx: Context, bytes: ByteArray): ScriptProject {
        val isZip = bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() &&
            bytes[2] == 3.toByte() && bytes[3] == 4.toByte()
        return if (isZip) {
            try {
                importZip(ctx, bytes)
            } catch (e: ImportException) {
                throw e
            } catch (e: Exception) {
                throw ImportException("Архив повреждён: ${e.message}")
            }
        } else {
            importLegacyJson(bytes) // старый формат: один JSON-файл
        }
    }

    private fun importZip(ctx: Context, bytes: ByteArray): ScriptProject {
        var project: ScriptProject? = null
        val spriteFiles = mutableMapOf<String, ByteArray>()
        val soundFiles = mutableMapOf<String, ByteArray>()

        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                when {
                    entry.name == PROJECT_JSON_ENTRY -> {
                        val text = zip.readBytes().toString(Charsets.UTF_8)
                        project = parseProjectJson(text)
                    }
                    entry.name.startsWith(SPRITES_DIR) && !entry.isDirectory -> {
                        val fileName = entry.name.removePrefix(SPRITES_DIR)
                        if (fileName.isNotBlank()) {
                            spriteFiles[fileName] = zip.readBytes()
                        }
                    }
                    entry.name.startsWith(SOUNDS_DIR) && !entry.isDirectory -> {
                        val fileName = entry.name.removePrefix(SOUNDS_DIR)
                        if (fileName.isNotBlank()) {
                            soundFiles[fileName] = zip.readBytes()
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val p = project ?: throw ImportException("Архив не содержит project.json")

        // Сохраняем файлы спрайтов
        if (spriteFiles.isNotEmpty()) {
            val spritesDir = SpriteRepository.spritesDir(ctx, p.id)
            spriteFiles.forEach { (name, data) ->
                safeChildFile(spritesDir, name).writeBytes(data)
            }
        }

        // Сохраняем файлы звуков
        if (soundFiles.isNotEmpty()) {
            val soundsDir = SoundRepository.soundsDir(ctx, p.id)
            soundFiles.forEach { (name, data) ->
                safeChildFile(soundsDir, name).writeBytes(data)
            }
        }

        return p
    }

    /**
     * Резолвит имя файла из ZIP-архива относительно [dir] и убеждается, что итоговый путь
     * не выходит за пределы [dir] (защита от zip-slip / path traversal через "../" в имени entry).
     */
    private fun safeChildFile(dir: File, name: String): File {
        val safeName = File(name).name
        if (safeName.isBlank() || safeName == "." || safeName == "..") {
            throw ImportException("Архив содержит недопустимое имя файла: $name")
        }
        val dirCanonical = dir.canonicalFile
        val target = File(dirCanonical, safeName).canonicalFile
        if (target.parentFile?.path != dirCanonical.path) {
            throw ImportException("Архив содержит недопустимый путь файла: $name")
        }
        return target
    }

    private fun importLegacyJson(bytes: ByteArray): ScriptProject =
        parseProjectJson(bytes.toString(Charsets.UTF_8), errorPrefix = "Файл")

    /**
     * Разбирает project.json: либо конверт `{formatVersion, project}`, либо голый проект (v1).
     * Проверяет, что ни конверт, ни схема проекта не новее, чем умеет это приложение.
     */
    private fun parseProjectJson(text: String, errorPrefix: String = "project.json"): ScriptProject {
        val root = runCatching { ProjectJson.json.parseToJsonElement(text).jsonObject }
            .getOrElse { throw ImportException("$errorPrefix повреждён или имеет неверный формат") }

        val projectJson: JsonObject = when {
            root.containsKey("project") && root.containsKey("formatVersion") -> {
                val ver = (root["formatVersion"] as? JsonPrimitive)?.intOrNull ?: 0
                if (ver > FORMAT_VERSION) throw newerVersion("формат архива v$ver")
                root["project"] as? JsonObject ?: throw ImportException("$errorPrefix: поле project повреждено")
            }
            root.containsKey("id") && root.containsKey("name") -> root
            else -> throw ImportException("Неизвестный формат файла")
        }

        val schema = ProjectMigrations.versionOf(projectJson)
        if (schema > ProjectMigrations.CURRENT_VERSION) throw newerVersion("схема проекта v$schema")

        val project = runCatching { ProjectJson.decode(projectJson) }
            .getOrElse { throw ImportException("Не удалось разобрать данные проекта: ${it.message}") }
        if (project.id.isBlank() || project.name.isBlank()) throw ImportException("$errorPrefix неполный или повреждён")
        return project
    }

    private fun newerVersion(what: String) =
        ImportException("Файл создан в более новой версии приложения ($what). Обновите SkriCode.")
}

class ImportException(message: String) : Exception(message)
