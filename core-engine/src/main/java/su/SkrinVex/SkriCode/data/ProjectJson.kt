package su.SkrinVex.SkriCode.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Единая точка (де)сериализации проектов. Все места, читающие или пишущие
 * project JSON (репозиторий, экспорт/импорт, сборка APK, runtime), идут через неё.
 */
object ProjectJson {
    val json = Json {
        ignoreUnknownKeys = true   // поля из более новой версии приложения не ломают чтение
        coerceInputValues = true   // null или неизвестный enum в поле с default -> default
        explicitNulls = false      // null-поля не пишутся (как было у Gson)
        encodeDefaults = true      // файл самодостаточен, не зависит от default'ов конкретной версии
        isLenient = true           // старые файлы могли содержать числа строками и т.п.
    }

    fun encode(project: ScriptProject): String =
        json.encodeToString(ScriptProject.serializer(), project.copy(schemaVersion = ProjectMigrations.CURRENT_VERSION))

    /** Разбирает project JSON любой поддерживаемой версии: миграции → модель → [normalize]. */
    fun decode(text: String): ScriptProject = decode(json.parseToJsonElement(text).jsonObject)

    fun decode(obj: JsonObject): ScriptProject =
        json.decodeFromJsonElement(ScriptProject.serializer(), ProjectMigrations.migrate(obj)).normalize()
}
