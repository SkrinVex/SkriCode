package su.SkrinVex.SkriCode.data

import kotlinx.serialization.Serializable
import su.SkrinVex.SkriCode.block.BlockDef
import su.SkrinVex.SkriCode.block.BlockFactory

// Модели проекта. Сериализуются kotlinx.serialization через [ProjectJson]:
// поля с значениями по умолчанию можно безопасно добавлять — в старых файлах
// они получат значение по умолчанию. Переименование/удаление поля или смена его
// смысла требует новой версии схемы и шага миграции в [ProjectMigrations].

@Serializable
enum class VarScope { GLOBAL, LOCAL }

@Serializable
data class ProjectVar(
    val name: String,
    val scope: VarScope,
    val value: String = "0"
)

@Serializable
data class ProjectTag(
    val name: String,
    val scope: VarScope
)

/** Таблица — именованный словарь ключ→значение */
@Serializable
data class ProjectTable(
    val name: String,
    val scope: VarScope,
    val entries: Map<String, String> = emptyMap()
)

@Serializable
enum class ScriptEvent(val label: String) {
    ON_START("При запуске"),
    ON_TAP("При касании объекта"),
    ON_HOLD("Пока зажат объект"),
    ON_COLLISION("При столкновении"),
    ON_COLLISION_END("При окончании столкновения"),
    FUNCTION("Функция")
}

@Serializable
data class Script(
    val id: String,
    val name: String,
    val event: ScriptEvent = ScriptEvent.ON_START,
    val eventTarget: String = "",
    val blocks: List<SerializedBlock> = emptyList(),
    val localVars: List<ProjectVar>? = emptyList(),
    val localTags: List<ProjectTag>? = emptyList(),
    val localTables: List<ProjectTable>? = emptyList(),
    val collapsedBlockIds: Set<String>? = emptySet(),  // сохранённые свёрнутые блоки
    val functionParams: List<String>? = emptyList()     // имена входных параметров функции, e.g. ["a", "b"]
)

/** Объект на локации (не привязан к скрипту, только визуальное позиционирование) */
@Serializable
data class LocationObject(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "",
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 100f,
    val height: Float = 60f,
    val radius: Float = 8f,
    val color: String = "#4F8EF7",
    val type: String = "rect"  // rect | circle | text
)

/** Сцена — независимый экран с собственными скриптами и объектами */
@Serializable
data class Scene(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val scripts: List<Script> = listOf(Script(java.util.UUID.randomUUID().toString(), "Скрипт 1")),
    val locationBlocks: List<SerializedBlock> = emptyList()
)

/** Метаданные спрайта — сам файл хранится в SpriteRepository */
@Serializable
data class SpriteAsset(
    val name: String,          // уникальный идентификатор (без расширения)
    val fileName: String,      // имя файла с расширением (e.g. "hero.png")
    val width: Int = 0,
    val height: Int = 0
)

/** Метаданные звука — сам аудиофайл хранится в SoundRepository */
@Serializable
data class SoundAsset(
    val name: String,          // уникальный идентификатор (без расширения)
    val fileName: String,      // имя файла с расширением (e.g. "jump.wav")
    val durationMs: Long = 0,  // длительность аудио в миллисекундах
    val sizeBytes: Long = 0    // размер файла в байтах
)

@Serializable
enum class ProjectOrientation { PORTRAIT, LANDSCAPE }

@Serializable
data class ScriptProject(
    val id: String,
    val name: String,
    /** Версия схемы файла проекта, см. [ProjectMigrations]. */
    val schemaVersion: Int = ProjectMigrations.CURRENT_VERSION,
    val orientation: ProjectOrientation? = ProjectOrientation.PORTRAIT,
    val packageName: String? = null,
    val appLabel: String? = null,       // кастомное название приложения (null = имя проекта)
    val versionName: String? = null,    // e.g. "1.0"
    val versionCode: Int? = null,       // e.g. 1
    val iconFileName: String? = null,   // имя файла иконки в SpriteRepository (null = дефолтная)
    val enableLogFile: Boolean? = null, // включить запись логов в файл
    val logDir: String? = null,         // директория для сохранения .skrilogs файлов
    val clearLogsOnStart: Boolean? = null, // очищать лог-файл при каждом запуске симуляции
    val scenes: List<Scene> = emptyList(),
    val activeSceneId: String? = null,
    val globalVars: List<ProjectVar> = emptyList(),
    val globalTags: List<ProjectTag> = emptyList(),
    val globalTables: List<ProjectTable> = emptyList(),
    val sprites: List<SpriteAsset> = emptyList(),
    val sounds: List<SoundAsset> = emptyList()
    // Старые поля корня (scripts, locationBlocks, variables, blocks) переносятся в сцены
    // миграцией v1→v2 в ProjectMigrations и в модели больше не хранятся.
)

@Serializable
data class SerializedBlock(
    val type: String,
    val params: Map<String, String> = emptyMap(),
    val id: String = java.util.UUID.randomUUID().toString(),
    val children: Map<String, List<SerializedBlock>>? = null,
    val pairId: String? = null,  // nullable для обратной совместимости со старыми сохранениями
    val enabled: Boolean? = null  // null/отсутствует = включён (обратная совместимость со старыми сохранениями)
)

fun BlockDef.serialize(): SerializedBlock = SerializedBlock(
    type, params.mapValues { it.value.value }, id,
    children = if (children.isEmpty()) null else children.mapValues { (_, blocks) -> blocks.map { it.serialize() } },
    pairId = pairId,
    enabled = if (enabled) null else false
)

fun SerializedBlock.deserialize(): BlockDef? = BlockFactory.create(type)?.let { proto ->
    var b = proto.copy(id = this.id, pairId = this.pairId ?: "", enabled = this.enabled != false)
    params.forEach { (k, v) ->
        if (b.params.containsKey(k)) {
            b = b.withParam(k, v)
        } else if ((k == "target" || k == "object") && b.params.containsKey("name")) {
            b = b.withParam("name", v)
        } else if ((k == "name" || k == "object") && b.params.containsKey("target")) {
            b = b.withParam("target", v)
        } else if ((k == "name" || k == "target") && b.params.containsKey("object")) {
            b = b.withParam("object", v)
        }
    }
    if (!children.isNullOrEmpty()) {
        b = b.copy(children = children.mapValues { (_, list) -> list.mapNotNull { it.deserialize() } })
    }
    b
}

/**
 * Приводит проект к инвариантам, на которые опирается редактор и движок:
 * есть хотя бы одна сцена, у каждой сцены есть хотя бы один скрипт,
 * activeSceneId указывает на существующую сцену, локальные переменные не
 * дублируют глобальные. Идемпотентна.
 */
fun ScriptProject.normalize(): ScriptProject {
    val currentScenes = scenes.ifEmpty {
        listOf(Scene(id = activeSceneId?.ifBlank { null } ?: id, name = "Сцена 1"))
    }.map { sc ->
        if (sc.scripts.isEmpty()) sc.copy(scripts = listOf(Script(java.util.UUID.randomUUID().toString(), "Скрипт 1")))
        else sc
    }
    val actId = activeSceneId?.takeIf { a -> currentScenes.any { it.id == a } } ?: currentScenes.first().id
    val gVarNames = globalVars.map { it.name }.toSet()
    val cleanedScenes = currentScenes.map { sc ->
        sc.copy(scripts = sc.scripts.map { s ->
            s.copy(localVars = s.localVars.orEmpty().filter { lv -> lv.name !in gVarNames })
        })
    }
    return copy(scenes = cleanedScenes, activeSceneId = actId)
}
