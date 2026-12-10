package su.SkrinVex.SkriCode.engine

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import su.SkrinVex.SkriCode.data.Backpack
import su.SkrinVex.SkriCode.data.BackpackItemType
import su.SkrinVex.SkriCode.data.ProjectJson
import su.SkrinVex.SkriCode.data.ProjectMigrations
import su.SkrinVex.SkriCode.data.ProjectOrientation
import su.SkrinVex.SkriCode.data.ScriptEvent
import su.SkrinVex.SkriCode.data.ScriptProject
import su.SkrinVex.SkriCode.data.Scene
import su.SkrinVex.SkriCode.data.Script
import su.SkrinVex.SkriCode.data.SerializedBlock
import su.SkrinVex.SkriCode.data.VarScope

/**
 * Совместимость с файлами, записанными прошлыми версиями приложения.
 * gson_v22_*.json сгенерированы настоящим Gson из моделей версии 2.2.
 */
class ProjectMigrationsTest {
    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResource("fixtures/$name")!!.readText()

    @Test
    fun gsonV22Project_readsFully() {
        val p = ProjectJson.decode(fixture("gson_v22_project.json"))
        assertEquals(ProjectMigrations.CURRENT_VERSION, p.schemaVersion)
        assertEquals("fixture-1", p.id)
        assertEquals("Старый проект", p.name)
        assertEquals(ProjectOrientation.LANDSCAPE, p.orientation)
        assertEquals("com.example.game", p.packageName)
        assertEquals(7, p.versionCode)
        assertEquals(true, p.enableLogFile)
        assertNull(p.logDir)
        assertEquals("sc-1", p.activeSceneId)
        assertEquals(listOf("sc-1", "sc-2"), p.scenes.map { it.id })

        val start = p.scenes[0].scripts[0]
        assertEquals(ScriptEvent.ON_START, start.event)
        assertEquals(listOf("b-1", "b-2", "b-3", "b-4"), start.blocks.map { it.id })
        assertEquals("p-1", start.blocks[1].pairId)
        assertEquals("{score} > 1", start.blocks[1].params["cond"])
        assertEquals(false, start.blocks[3].enabled)
        assertNull(start.blocks[0].enabled)
        assertEquals("sim_physics", start.blocks[3].children!!["setup"]!!.single().type)
        assertEquals(setOf("b-2"), start.collapsedBlockIds)
        assertEquals(listOf("tmp"), start.localVars!!.map { it.name }) // score затенял глобальную

        val tap = p.scenes[0].scripts[1]
        assertEquals(ScriptEvent.ON_TAP, tap.event)
        assertEquals("hero", tap.eventTarget)
        assertEquals(listOf("a", "b"), tap.functionParams)

        assertEquals("wall", p.scenes[0].locationBlocks.single().params["name"])
        assertEquals(1, p.scenes[1].scripts.size) // пустая сцена получила скрипт
        assertEquals("5", p.globalVars.single().value)
        assertEquals("enemy", p.globalTags.single().name)
        assertEquals(mapOf("sword" to "1"), p.globalTables.single().entries)
        assertEquals(48, p.sprites.single().height)
        assertEquals(1024L, p.sounds.single().sizeBytes)
    }

    @Test
    fun gsonV22Project_survivesRoundTrip() {
        val p = ProjectJson.decode(fixture("gson_v22_project.json"))
        assertEquals(p, ProjectJson.decode(ProjectJson.encode(p)))
    }

    @Test
    fun legacyRootScripts_movedIntoScene() {
        val p = ProjectJson.decode(fixture("legacy_root_scripts.json"))
        val scene = p.scenes.single()
        assertEquals(scene.id, p.activeSceneId)
        assertEquals("Сцена 1", scene.name)
        assertEquals("s-old", scene.scripts.single().id)
        assertEquals("b-old", scene.scripts.single().blocks.single().id)
        assertEquals("l-old", scene.locationBlocks.single().id)
        // из legacy `variables` переносятся только глобальные
        assertEquals(listOf("score"), p.globalVars.map { it.name })
        assertEquals("3", p.globalVars.single().value)
    }

    @Test
    fun legacyRootBlocks_becomeDefaultScript() {
        val p = ProjectJson.decode(fixture("legacy_root_blocks.json"))
        val script = p.scenes.single().scripts.single()
        assertEquals("Скрипт 1", script.name)
        assertEquals(listOf("b1", "b2"), script.blocks.map { it.id })
    }

    @Test
    fun migratedFile_hasNoLegacyKeys_andCurrentVersion() {
        val raw = ProjectJson.json.parseToJsonElement(fixture("legacy_root_scripts.json")).jsonObject
        val m = ProjectMigrations.migrate(raw)
        assertEquals(ProjectMigrations.CURRENT_VERSION, m["schemaVersion"]!!.jsonPrimitive.content.toInt())
        listOf("scripts", "locationBlocks", "variables", "blocks").forEach { assertFalse(it, m.containsKey(it)) }
    }

    @Test
    fun encode_writesSchemaVersion_andReadsBackWithoutMigration() {
        val text = ProjectJson.encode(ScriptProject(id = "x", name = "X", schemaVersion = 1))
        val obj = ProjectJson.json.parseToJsonElement(text).jsonObject
        assertEquals(ProjectMigrations.CURRENT_VERSION, ProjectMigrations.versionOf(obj))
        assertEquals("x", ProjectJson.decode(text).id)
    }

    @Test
    fun tolerant_toUnknownFields_nulls_badEnums_andQuotedNumbers() {
        val text = """
            {"schemaVersion":2,"id":"t","name":"T","futureField":{"a":1},
             "orientation":"DIAGONAL","versionCode":"3","globalVars":null,
             "scenes":[{"id":"s","name":"S","scripts":[{"id":"sc","name":"N","event":"ON_SHAKE","blocks":null}]}]}
        """.trimIndent()
        val p = ProjectJson.decode(text)
        assertEquals(ProjectOrientation.PORTRAIT, p.orientation)   // неизвестный enum -> default
        assertEquals(3, p.versionCode)                             // число строкой
        assertTrue(p.globalVars.isEmpty())                         // null -> default
        assertEquals(ScriptEvent.ON_START, p.scenes.single().scripts.single().event)
        assertTrue(p.scenes.single().scripts.single().blocks.isEmpty())
    }

    @Test
    fun newerSchema_isReadAsIs() {
        val p = ProjectJson.decode("""{"schemaVersion":99,"id":"n","name":"N","scenes":[{"id":"s","name":"S"}]}""")
        assertEquals("s", p.scenes.single().id)
    }

    @Test
    fun gsonV22Backpack_reads() {
        val bp = ProjectJson.json.decodeFromString(Backpack.serializer(), fixture("gson_v22_backpack.json"))
        val item = bp.items.single()
        assertEquals(BackpackItemType.SCRIPT, item.type)
        assertEquals("s-1", item.script!!.id)
        assertEquals(4, item.script!!.blocks.size)
    }

    @Test
    fun gsonV22SavedTable_reads() {
        val ser = MapSerializer(String.serializer(), String.serializer())
        assertEquals(mapOf("sword" to "1", "gold" to "250"), ProjectJson.json.decodeFromString(ser, fixture("gson_v22_table.json")))
    }

    @Test
    fun modelDefaults_matchWhatEditorExpects() {
        val s = Scene(name = "S")
        assertEquals(1, s.scripts.size)
        val b = SerializedBlock(type = "t")
        assertNull(b.children); assertNull(b.pairId); assertNull(b.enabled)
        assertEquals(VarScope.GLOBAL, VarScope.valueOf("GLOBAL"))
        assertEquals(ScriptEvent.ON_START, Script("i", "n").event)
    }
}
