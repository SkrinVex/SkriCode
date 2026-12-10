package su.SkrinVex.SkriCode.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.UUID

/**
 * Миграции формата проекта. Работают над сырым JSON до разбора в модель, поэтому
 * могут переносить и переименовывать поля, которых в текущей модели уже нет.
 *
 * Как добавить новую версию:
 *  1. увеличить [CURRENT_VERSION];
 *  2. добавить в [steps] функцию `vN -> vN+1`;
 *  3. добавить тест в ProjectMigrationsTest с образцом файла старой версии.
 */
object ProjectMigrations {
    /** Файлы без поля schemaVersion считаются версией 1 (всё, что писалось через Gson). */
    const val LEGACY_VERSION = 1
    const val CURRENT_VERSION = 2

    private val steps: Map<Int, (JsonObject) -> JsonObject> = mapOf(
        1 to ::v1toV2
    )

    fun versionOf(obj: JsonObject): Int =
        (obj["schemaVersion"] as? JsonPrimitive)?.intOrNull ?: LEGACY_VERSION

    fun migrate(obj: JsonObject): JsonObject {
        var cur = obj
        var v = versionOf(cur)
        // Файл из более новой версии: мигрировать нечем, читаем как есть (неизвестные поля игнорируются).
        while (v < CURRENT_VERSION) {
            val step = steps[v] ?: error("Нет миграции проекта с версии $v")
            cur = step(cur).with("schemaVersion", JsonPrimitive(v + 1))
            v++
        }
        return cur
    }

    /**
     * v1 → v2: старые проекты хранили скрипты, объекты локации и блоки в корне,
     * а переменные — в поле `variables`. Переносим всё это в «Сцену 1».
     */
    private fun v1toV2(o: JsonObject): JsonObject {
        val id = o.str("id") ?: ""
        var r = o
        if (o.arr("scenes").isNullOrEmpty()) {
            val rootScripts = o.arr("scripts").orEmpty()
            val scripts = if (rootScripts.isNotEmpty()) JsonArray(rootScripts) else JsonArray(listOf(buildJsonObject {
                put("id", UUID.randomUUID().toString())
                put("name", "Скрипт 1")
                put("blocks", JsonArray(o.arr("blocks").orEmpty()))
            }))
            val sceneId = o.str("activeSceneId")?.takeIf { it.isNotBlank() } ?: id
            val scene = buildJsonObject {
                put("id", sceneId)
                put("name", "Сцена 1")
                put("scripts", scripts)
                put("locationBlocks", JsonArray(o.arr("locationBlocks").orEmpty()))
            }
            r = r.with("scenes", JsonArray(listOf(scene))).with("activeSceneId", JsonPrimitive(sceneId))
        }
        if (o["globalVars"] == null || o["globalVars"] is JsonNull) {
            val legacyVars = o.arr("variables").orEmpty().filter {
                ((it as? JsonObject)?.get("scope") as? JsonPrimitive)?.content == VarScope.GLOBAL.name
            }
            r = r.with("globalVars", JsonArray(legacyVars))
        }
        return r.without("scripts", "locationBlocks", "variables", "blocks")
    }

    // --- helpers ---
    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.arr(key: String): List<JsonElement>? = this[key] as? JsonArray

    private fun JsonObject.with(key: String, value: JsonElement) = JsonObject(this + (key to value))

    private fun JsonObject.without(vararg keys: String) = JsonObject(this - keys.toSet())
}
