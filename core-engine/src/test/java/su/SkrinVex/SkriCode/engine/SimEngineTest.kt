package su.SkrinVex.SkriCode.engine

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import su.SkrinVex.SkriCode.data.ProjectVar
import su.SkrinVex.SkriCode.data.Script
import su.SkrinVex.SkriCode.data.ScriptEvent
import su.SkrinVex.SkriCode.data.SerializedBlock
import su.SkrinVex.SkriCode.data.VarScope

class SimEngineTest {

    @Test
    fun testSimEngineRun_CreateAndMove() = runBlocking {
        val createBlock = SerializedBlock(
            type = "sim_create",
            params = mapOf(
                "name" to "hero",
                "x" to "10",
                "y" to "20",
                "width" to "50",
                "height" to "50",
                "color" to "#FF0000"
            )
        )
        val moveBlock = SerializedBlock(
            type = "sim_move",
            params = mapOf(
                "name" to "hero",
                "mode" to "step",
                "x" to "15",
                "y" to "5"
            )
        )

        val script = Script(
            id = "s1",
            name = "InitScript",
            event = ScriptEvent.ON_START,
            blocks = listOf(createBlock, moveBlock)
        )

        val state = SimEngine.run(
            scripts = listOf(script),
            globalVarDefs = emptyList()
        )

        val hero = state.objects["hero"]
        assertNotNull(hero)
        assertEquals(25f, hero!!.x, 0.001f)
        assertEquals(25f, hero.y, 0.001f)
    }

    @Test
    fun testSimEngineSelectivePropertyMerge() = runBlocking {
        // Initial state with falling object
        val obj = SimObject(
            name = "hero",
            x = 100f,
            y = 50f, // Live position that had moved from initial 0
            width = 40f,
            height = 40f,
            radius = 0f,
            color = Color.Blue,
            tapScriptId = "tap1"
        )
        val state = SimState(
            objects = mapOf("hero" to obj)
        )

        // Script only changes the color
        val colorBlock = SerializedBlock(
            type = "sim_color",
            params = mapOf(
                "name" to "hero",
                "color" to "#00FF00"
            )
        )
        val script = Script(
            id = "tap1",
            name = "ChangeColor",
            event = ScriptEvent.ON_TAP,
            eventTarget = "hero",
            blocks = listOf(colorBlock)
        )

        // Simulate that while tap script executed, hero had moved further in live simulation (y = 40f)
        val liveState = state.copy(
            objects = mapOf("hero" to obj.copy(y = 40f))
        )

        val finalState = SimEngine.runTap(
            scriptId = "tap1",
            scripts = listOf(script),
            currentState = state,
            getLatestState = { liveState }
        )

        val updatedHero = finalState.objects["hero"]
        assertNotNull(updatedHero)
        // Position y must remain 40f (live) instead of being overwritten with 50f!
        assertEquals(40f, updatedHero!!.y, 0.001f)
        assertEquals(SimEngine.parseColor("#00FF00"), updatedHero.color)
    }

    @Test
    fun testMissingObjectErrorLogging() = runBlocking {
        // Script trying to move a non-existent object "ghost"
        val moveBlock = SerializedBlock(
            type = "sim_move",
            params = mapOf(
                "name" to "ghost",
                "mode" to "step",
                "x" to "10",
                "y" to "10"
            )
        )
        val script = Script(
            id = "s_err",
            name = "ErrorScript",
            event = ScriptEvent.ON_START,
            blocks = listOf(moveBlock)
        )

        val state = SimEngine.run(
            scripts = listOf(script),
            globalVarDefs = emptyList()
        )

        org.junit.Assert.assertTrue(
            "State should contain an error about missing object",
            state.errors.any { it.contains("Объект «ghost» не найден") }
        )
    }

    @Test
    fun testMissingSpriteErrorLogging() = runBlocking {
        // Script creating an object with unknown sprite
        val spriteBlock = SerializedBlock(
            type = "sim_sprite",
            params = mapOf(
                "name" to "player",
                "sprite" to "missing_texture"
            )
        )
        val script = Script(
            id = "s_sprite_err",
            name = "SpriteErrorScript",
            event = ScriptEvent.ON_START,
            blocks = listOf(spriteBlock)
        )

        val state = SimEngine.run(
            scripts = listOf(script),
            globalVarDefs = emptyList()
        )

        org.junit.Assert.assertTrue(
            "State should contain an error about missing sprite",
            state.errors.any { it.contains("Спрайт «missing_texture» не найден") }
        )
    }

    @Test
    fun testScriptWithTextureChangeAndAnimationAcrossWaitTimers() = runBlocking {
        val spriteAssets = listOf(
            su.SkrinVex.SkriCode.data.SpriteAsset("msf_1000011921", "msf_1000011921.png", 600, 100),
            su.SkrinVex.SkriCode.data.SpriteAsset("msf_1000017168", "msf_1000017168.png", 200, 200)
        )
        val r1 = SimObject(name = "r1", x = 100f, y = 100f, width = 150f, height = 150f, radius = 0f, color = Color.White, tapScriptId = "tap_r1")
        val rect3 = SimObject(
            name = "rect3", x = 0f, y = 0f, width = 1080f, height = 1920f, radius = 0f, color = Color.Black,
            spriteName = "msf_1000011921", animCols = 3, animPlaying = true
        )
        val initialSimState = SimState(
            objects = mapOf("r1" to r1, "rect3" to rect3),
            sprites = spriteAssets
        )

        val setTexBlock = SerializedBlock(
            type = "set_texture",
            params = mapOf("name" to "r1", "sprite" to "msf_1000017168")
        )
        val waitBlock1 = SerializedBlock(
            type = "wait_open",
            params = mapOf("seconds" to "0.02", "count" to "1")
        )
        val waitClose1 = SerializedBlock(type = "wait_close", params = emptyMap())

        val createR2Block = SerializedBlock(
            type = "sim_create",
            params = mapOf(
                "name" to "r2",
                "x" to "50",
                "y" to "50",
                "width" to "400",
                "height" to "300",
                "color" to "#4F8EF7"
            )
        )
        val animPlayR2 = SerializedBlock(
            type = "anim_play",
            params = mapOf(
                "name" to "r2",
                "sprite" to "msf_1000011921",
                "cols" to "6",
                "rows" to "1",
                "fps" to "6",
                "loop" to "true"
            )
        )
        val waitBlock2 = SerializedBlock(
            type = "wait_open",
            params = mapOf("seconds" to "0.02", "count" to "1")
        )
        val waitClose2 = SerializedBlock(type = "wait_close", params = emptyMap())

        val tapScript = Script(
            id = "tap_r1",
            name = "TapR1Script",
            event = ScriptEvent.ON_TAP,
            eventTarget = "r1",
            blocks = listOf(setTexBlock, waitBlock1, waitClose1, createR2Block, animPlayR2, waitBlock2, waitClose2)
        )

        var liveState = initialSimState

        val finalState = SimEngine.runTap(
            scriptId = "tap_r1",
            scripts = listOf(tapScript),
            currentState = initialSimState,
            getLatestState = { liveState },
            onUpdate = { live -> liveState = live }
        )

        val finalR1 = finalState.objects["r1"]
        assertNotNull("r1 must exist in finalState", finalR1)
        assertEquals("r1 must retain updated texture msf_1000017168", "msf_1000017168", finalR1!!.spriteName)

        val finalR2 = finalState.objects["r2"]
        assertNotNull("r2 must exist in finalState even after wait timer", finalR2)
        assertEquals("r2 must have sprite msf_1000011921", "msf_1000011921", finalR2!!.spriteName)
        assertEquals("r2 must have 6 animation columns", 6, finalR2.animCols)
        org.junit.Assert.assertTrue("r2 animation must be playing", finalR2.animPlaying)

        val finalRect3 = finalState.objects["rect3"]
        assertNotNull("rect3 must still exist", finalRect3)
        assertEquals("rect3 sprite must be preserved", "msf_1000011921", finalRect3!!.spriteName)
    }

    @Test
    fun testWhitespaceRobustnessInObjectNamesAndEventBindings() = runBlocking {
        val createBlock = SerializedBlock(
            type = "sim_create",
            params = mapOf("name" to "Револьвер ", "x" to "0", "y" to "0", "width" to "100", "height" to "100", "color" to "#FFFFFF")
        )
        val startScript = Script(
            id = "start_1",
            name = "Start",
            event = ScriptEvent.ON_START,
            blocks = listOf(createBlock)
        )

        val rotateBlock = SerializedBlock(
            type = "sim_rotate",
            params = mapOf("name" to "Револьвер", "mode" to "step", "angle" to "15")
        )
        val tapScript = Script(
            id = "tap_1",
            name = "Tap",
            event = ScriptEvent.ON_TAP,
            eventTarget = "Револьвер",
            blocks = listOf(rotateBlock)
        )

        val state = SimEngine.run(
            scripts = listOf(startScript, tapScript),
            globalVarDefs = emptyList()
        )

        val gun = state.objects["Револьвер"] ?: state.objects["Револьвер "]
        assertNotNull("Gun object must exist", gun)
        assertEquals("tapScriptId must be bound to gun despite trailing space", "tap_1", gun!!.tapScriptId)

        val afterTap = SimEngine.runTap(
            scriptId = "tap_1",
            scripts = listOf(startScript, tapScript),
            currentState = state
        )

        val gunAfter = afterTap.objects["Револьвер"] ?: afterTap.objects["Револьвер "]
        assertNotNull("Gun object must exist after tap", gunAfter)
        assertEquals("Rotation must be 15 degrees", 15f, gunAfter!!.rotation, 0.001f)
    }

    @Test
    fun testSimTouchDisableAndEnable() = runBlocking {
        val createObj = SerializedBlock(
            type = "sim_create",
            params = mapOf("name" to "btn", "x" to "0", "y" to "0", "width" to "100", "height" to "100", "color" to "#FFFFFF")
        )
        val disableTouch = SerializedBlock(
            type = "sim_touch_disable",
            params = mapOf("name" to "btn")
        )
        val enableTouch = SerializedBlock(
            type = "sim_touch_enable",
            params = mapOf("name" to "btn")
        )

        val scriptDisable = Script(
            id = "s_disable",
            name = "Disable",
            event = ScriptEvent.ON_START,
            blocks = listOf(createObj, disableTouch)
        )

        val stateDisabled = SimEngine.run(
            scripts = listOf(scriptDisable),
            globalVarDefs = emptyList()
        )

        val btnDisabled = stateDisabled.objects["btn"]
        assertNotNull("btn must exist", btnDisabled)
        org.junit.Assert.assertFalse("touchEnabled must be false after sim_touch_disable", btnDisabled!!.touchEnabled)

        val scriptEnable = Script(
            id = "s_enable",
            name = "Enable",
            event = ScriptEvent.ON_START,
            blocks = listOf(enableTouch)
        )

        val stateEnabled = SimEngine.runTap(
            scriptId = "s_enable",
            scripts = listOf(scriptEnable),
            currentState = stateDisabled
        )

        val btnEnabled = stateEnabled.objects["btn"]
        assertNotNull("btn must exist", btnEnabled)
        org.junit.Assert.assertTrue("touchEnabled must be true after sim_touch_enable", btnEnabled!!.touchEnabled)
    }

    @Test
    fun testWaitTimerExecutesImmediatelyOnFirstTick() = runBlocking {
        val createObj = SerializedBlock(
            type = "sim_create",
            params = mapOf("name" to "spinner", "x" to "0", "y" to "0", "width" to "100", "height" to "100", "color" to "#FFFFFF")
        )
        val rotateBlock = SerializedBlock(
            type = "sim_rotate",
            params = mapOf("name" to "spinner", "mode" to "step", "angle" to "20")
        )
        val waitOpen = SerializedBlock(
            type = "wait_open",
            params = mapOf("seconds" to "0.05", "count" to "2")
        )
        val waitClose = SerializedBlock(type = "wait_close", params = emptyMap())

        val script = Script(
            id = "spin_script",
            name = "Spin",
            event = ScriptEvent.ON_START,
            blocks = listOf(createObj, waitOpen, rotateBlock, waitClose)
        )

        val updates = mutableListOf<Float>()
        val finalState = SimEngine.run(
            scripts = listOf(script),
            globalVarDefs = emptyList(),
            onUpdate = { live ->
                live.objects["spinner"]?.rotation?.let { updates.add(it) }
            }
        )

        val spinner = finalState.objects["spinner"]
        assertNotNull("spinner must exist", spinner)
        assertEquals("spinner must have rotated 2 * 20 = 40 degrees", 40f, spinner!!.rotation, 0.001f)
        org.junit.Assert.assertTrue("updates should capture rotations", updates.contains(20f) && updates.contains(40f))
    }

    @Test
    fun testRussianRouletteButtonResizeAndRestoreWithWaitOpen() = runBlocking {
        val createObj = SerializedBlock(
            type = "sim_create",
            params = mapOf("name" to "Play", "x" to "0", "y" to "0", "width" to "250", "height" to "100", "color" to "#FFFFFF")
        )
        val enlarge = SerializedBlock(
            type = "sim_resize",
            params = mapOf("name" to "Play", "width" to "300", "height" to "150")
        )
        val waitOpen = SerializedBlock(
            type = "wait_open",
            params = mapOf("seconds" to "0.02", "count" to "1")
        )
        val restore = SerializedBlock(
            type = "sim_resize",
            params = mapOf("name" to "Play", "width" to "250", "height" to "100")
        )
        val waitClose = SerializedBlock(type = "wait_close", params = emptyMap())

        val script = Script(
            id = "s_play",
            name = "Play",
            event = ScriptEvent.ON_START,
            blocks = listOf(createObj, enlarge, waitOpen, restore, waitClose)
        )

        val widths = mutableListOf<Float>()
        val finalState = SimEngine.run(
            scripts = listOf(script),
            globalVarDefs = emptyList(),
            onUpdate = { live ->
                live.objects["Play"]?.width?.let { widths.add(it) }
            }
        )

        val btn = finalState.objects["Play"]
        assertNotNull("btn must exist", btn)
        assertEquals("btn must be restored to 250", 250f, btn!!.width, 0.001f)
        org.junit.Assert.assertTrue("intermediate updates MUST have captured enlarged width 300: $widths", widths.contains(300f))
    }

    @Test
    fun testProject4ForLoopWithWaitOpen() = runBlocking {
        val forOpen = SerializedBlock(
            type = "for_loop_open",
            params = mapOf("count" to "5")
        )
        val setVar = SerializedBlock(
            type = "set_var",
            params = mapOf("name" to "Time_Intro", "value" to "\$add({Time_Intro}, 1)")
        )
        val waitOpen = SerializedBlock(
            type = "wait_open",
            params = mapOf("seconds" to "0.01", "count" to "1")
        )
        val forClose = SerializedBlock(type = "for_loop_close", params = emptyMap())
        val waitClose = SerializedBlock(type = "wait_close", params = emptyMap())

        val script = Script(
            id = "s_loop",
            name = "Intro",
            event = ScriptEvent.ON_START,
            blocks = listOf(forOpen, setVar, waitOpen, forClose, waitClose)
        )

        val finalState = SimEngine.run(
            scripts = listOf(script),
            globalVarDefs = listOf(su.SkrinVex.SkriCode.data.ProjectVar("Time_Intro", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "0"))
        )

        assertEquals("Time_Intro must be 5 after 5 iterations", "5", finalState.globalVars["Time_Intro"])
    }

    @Test
    fun testProject4ScreenHeightDivisionInLandscape() = runBlocking {
        ExprEval.updateDeviceResolution(1080f, 2400f)
        ExprEval.setOrientation(su.SkrinVex.SkriCode.data.ProjectOrientation.LANDSCAPE)

        val textBlock = SerializedBlock(
            type = "sim_text",
            params = mapOf(
                "name" to "ReadText",
                "text" to "None",
                "x" to "0",
                "y" to "0",
                "width" to "\$screenWidth",
                "height" to "\$screenHeight / 30",
                "size" to "16"
            )
        )

        val script = Script(
            id = "s_txt",
            name = "Text",
            event = ScriptEvent.ON_START,
            blocks = listOf(textBlock)
        )

        val finalState = SimEngine.run(
            scripts = listOf(script),
            globalVarDefs = emptyList()
        )

        val obj = finalState.objects["ReadText"]
        assertNotNull("ReadText must exist", obj)
        assertEquals("width must be screenWidth in landscape (2400)", 2400f, obj!!.width, 0.1f)
        assertEquals("height must be screenHeight / 30 in landscape (1080 / 30 = 36)", 36f, obj.height, 0.1f)
    }

    @Test
    fun testHierarchicalIfBlocksInElseBranch() = runBlocking {
        // Тест на иерархическую вложенность IfBlock внутри else ветки
        // If (choice == 1) then res="1" else [
        //   If (choice == 2) then res="2" else [
        //     If (choice == 3) then res="3"
        //   ]
        // ]
        fun createIfScript(): Script {
            val if3 = SerializedBlock(
                type = "if_block",
                params = mapOf("left" to "{choice}", "op" to "==", "right" to "3"),
                children = mapOf(
                    "then" to listOf(SerializedBlock(type = "set_var", params = mapOf("name" to "res", "value" to "3")))
                )
            )
            val if2 = SerializedBlock(
                type = "if_block",
                params = mapOf("left" to "{choice}", "op" to "==", "right" to "2"),
                children = mapOf(
                    "then" to listOf(SerializedBlock(type = "set_var", params = mapOf("name" to "res", "value" to "2"))),
                    "else" to listOf(if3)
                )
            )
            val if1 = SerializedBlock(
                type = "if_block",
                params = mapOf("left" to "{choice}", "op" to "==", "right" to "1"),
                children = mapOf(
                    "then" to listOf(SerializedBlock(type = "set_var", params = mapOf("name" to "res", "value" to "1"))),
                    "else" to listOf(if2)
                )
            )
            return Script(
                id = "s_nested_if",
                name = "NestedIf",
                event = ScriptEvent.ON_START,
                blocks = listOf(if1)
            )
        }

        // Проверяем для choice = 3
        val state3 = SimEngine.run(
            scripts = listOf(createIfScript()),
            globalVarDefs = listOf(
                su.SkrinVex.SkriCode.data.ProjectVar("choice", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "3"),
                su.SkrinVex.SkriCode.data.ProjectVar("res", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "0")
            )
        )
        assertEquals("When choice is 3, res must be 3", "3", state3.globalVars["res"])

        // Проверяем для choice = 2
        val state2 = SimEngine.run(
            scripts = listOf(createIfScript()),
            globalVarDefs = listOf(
                su.SkrinVex.SkriCode.data.ProjectVar("choice", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "2"),
                su.SkrinVex.SkriCode.data.ProjectVar("res", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "0")
            )
        )
        assertEquals("When choice is 2, res must be 2", "2", state2.globalVars["res"])

        // Проверяем для choice = 1
        val state1 = SimEngine.run(
            scripts = listOf(createIfScript()),
            globalVarDefs = listOf(
                su.SkrinVex.SkriCode.data.ProjectVar("choice", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "1"),
                su.SkrinVex.SkriCode.data.ProjectVar("res", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "0")
            )
        )
        assertEquals("When choice is 1, res must be 1", "1", state1.globalVars["res"])
    }

    @Test
    fun testWhileLoopExecution() = runBlocking {
        val whileOpen = SerializedBlock(
            type = "while_loop_open",
            params = mapOf("left" to "{i}", "op" to "<", "right" to "5")
        )
        val incVar = SerializedBlock(
            type = "set_var",
            params = mapOf("name" to "i", "value" to "\$add({i}, 1)")
        )
        val whileClose = SerializedBlock(type = "while_loop_close", params = emptyMap())

        val script = Script(
            id = "s_while",
            name = "WhileTest",
            event = ScriptEvent.ON_START,
            blocks = listOf(whileOpen, incVar, whileClose)
        )

        val finalState = SimEngine.run(
            scripts = listOf(script),
            globalVarDefs = listOf(su.SkrinVex.SkriCode.data.ProjectVar("i", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "0"))
        )

        assertEquals("i must be 5 after while loop", "5", finalState.globalVars["i"])
    }

    @Test
    fun testTableOperations() = runBlocking {
        val setTbl = SerializedBlock(
            type = "table_set",
            params = mapOf("table" to "highscore", "key" to "player1", "value" to "999")
        )
        val getTbl = SerializedBlock(
            type = "table_get",
            params = mapOf("table" to "highscore", "key" to "player1", "var" to "loadedScore")
        )

        val script = Script(
            id = "s_tbl",
            name = "TableTest",
            event = ScriptEvent.ON_START,
            blocks = listOf(setTbl, getTbl)
        )

        val finalState = SimEngine.run(
            scripts = listOf(script),
            globalVarDefs = listOf(su.SkrinVex.SkriCode.data.ProjectVar("loadedScore", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "0"))
        )

        assertEquals("Table value must be retrieved into loadedScore", "999", finalState.globalVars["loadedScore"])
    }

    @Test
    fun testTagSelectorModification() = runBlocking {
        val obj1 = SerializedBlock(type = "sim_create", params = mapOf("name" to "enemy1", "x" to "10", "y" to "20"))
        val obj2 = SerializedBlock(type = "sim_create", params = mapOf("name" to "enemy2", "x" to "30", "y" to "40"))
        val tag1 = SerializedBlock(type = "set_tag", params = mapOf("object" to "enemy1", "tag" to "mobs"))
        val tag2 = SerializedBlock(type = "set_tag", params = mapOf("object" to "enemy2", "tag" to "mobs"))
        val hideMobs = SerializedBlock(type = "sim_hide", params = mapOf("name" to "#mobs"))

        val script = Script(
            id = "s_tags",
            name = "TagTest",
            event = ScriptEvent.ON_START,
            blocks = listOf(obj1, obj2, tag1, tag2, hideMobs)
        )

        val finalState = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())

        assertNotNull("enemy1 must exist", finalState.objects["enemy1"])
        assertNotNull("enemy2 must exist", finalState.objects["enemy2"])
        assertEquals("enemy1 must be hidden via #mobs tag", false, finalState.objects["enemy1"]?.visible)
        assertEquals("enemy2 must be hidden via #mobs tag", false, finalState.objects["enemy2"]?.visible)
    }

    @Test
    fun testTouchEnableDisable() = runBlocking {
        val create = SerializedBlock(type = "sim_create", params = mapOf("name" to "btn", "x" to "0", "y" to "0"))
        val disable = SerializedBlock(type = "sim_touch_disable", params = mapOf("name" to "btn"))

        val script1 = Script(id = "s_t1", name = "T1", event = ScriptEvent.ON_START, blocks = listOf(create, disable))
        val state1 = SimEngine.run(scripts = listOf(script1), globalVarDefs = emptyList())
        assertEquals("Touch must be disabled", false, state1.objects["btn"]?.touchEnabled)

        val enable = SerializedBlock(type = "sim_touch_enable", params = mapOf("name" to "btn"))
        val script2 = Script(id = "s_t2", name = "T2", event = ScriptEvent.ON_START, blocks = listOf(create, disable, enable))
        val state2 = SimEngine.run(scripts = listOf(script2), globalVarDefs = emptyList())
        assertEquals("Touch must be re-enabled", true, state2.objects["btn"]?.touchEnabled)
    }

    @Test
    fun testBlockReorderingIndexCalculation() {
        // [B0, B1, B2, B3, B4] (total = 5)
        fun calcNewIndex(currentIndex: Int, targetNum: Int, mode: String, totalBlocks: Int): Int {
            val target0 = targetNum - 1
            val newIndex = if (mode == "above") {
                if (currentIndex > target0) target0 else target0 - 1
            } else {
                if (currentIndex > target0) target0 + 1 else target0
            }
            return newIndex.coerceIn(0, totalBlocks - 1)
        }

        // Переместить блок 4 (index 3) НАД блоком 1 (index 0) -> target = 0
        assertEquals(0, calcNewIndex(currentIndex = 3, targetNum = 1, mode = "above", totalBlocks = 5))

        // Переместить блок 1 (index 0) ПОД блок 5 (index 4) -> target = 4
        assertEquals(4, calcNewIndex(currentIndex = 0, targetNum = 5, mode = "below", totalBlocks = 5))

        // Переместить блок 4 (index 3) ПОД блок 2 (index 1) -> target = 2
        assertEquals(2, calcNewIndex(currentIndex = 3, targetNum = 2, mode = "below", totalBlocks = 5))

        // Переместить блок 2 (index 1) НАД блоком 4 (index 3) -> target = 2
        assertEquals(2, calcNewIndex(currentIndex = 1, targetNum = 4, mode = "above", totalBlocks = 5))
    }

    @Test
    fun testStaticPhysicsBodyCannotBeMovedByImpulseOrMove() = runBlocking {
        val create = SerializedBlock(type = "sim_create", params = mapOf("name" to "wall", "x" to "0", "y" to "0"))
        val physics = SerializedBlock(type = "sim_physics", params = mapOf("name" to "wall", "static" to "true"))
        val impulse = SerializedBlock(type = "physics_impulse", params = mapOf("name" to "wall", "vx" to "100", "vy" to "50"))
        val move = SerializedBlock(type = "physics_move", params = mapOf("name" to "wall", "speed" to "200"))

        val script = Script(id = "s_static", name = "StaticTest", event = ScriptEvent.ON_START, blocks = listOf(create, physics, impulse, move))
        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())

        val wall = state.objects["wall"]
        assertNotNull("wall must exist", wall)
        assertNotNull("physicsBody must exist", wall!!.physicsBody)
        assertEquals("wall must be static", true, wall.physicsBody!!.isStatic)
        assertEquals("velocityX must remain 0", 0f, wall.physicsBody!!.velocityX, 0.001f)
        assertEquals("velocityY must remain 0", 0f, wall.physicsBody!!.velocityY, 0.001f)
    }

    @Test
    fun testSimBgColorBlockSetsBackgroundColor() = runBlocking {
        val bgBlock = SerializedBlock(type = "sim_bg_color", params = mapOf("color" to "#38BDF8"))
        val script = Script(id = "s_bg", name = "BgTest", event = ScriptEvent.ON_START, blocks = listOf(bgBlock))
        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())

        assertEquals(Color(0xFF38BDF8), state.backgroundColor)
    }

    @Test
    fun testManualHitboxPointsWithNegativeCoords() = runBlocking {
        val create = SerializedBlock(type = "sim_create", params = mapOf("name" to "hero", "x" to "0", "y" to "0"))
        val hitboxBlock = SerializedBlock(
            type = "sim_hitbox",
            params = mapOf(
                "name" to "hero",
                "type" to "manual",
                "points" to "-50.0,30.0;50.0,30.0;0.0,-30.0"
            )
        )
        val script = Script(id = "s_hb", name = "HbTest", event = ScriptEvent.ON_START, blocks = listOf(create, hitboxBlock))
        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())

        val hero = state.objects["hero"]
        assertNotNull("hero must exist", hero)
        assertEquals(HitboxType.MANUAL, hero!!.hitbox.type)
        assertEquals(3, hero.hitbox.points.size)
        assertEquals(-50f, hero.hitbox.points[0].first, 0.001f)
        assertEquals(30f, hero.hitbox.points[0].second, 0.001f)
        assertEquals(50f, hero.hitbox.points[1].first, 0.001f)
        assertEquals(30f, hero.hitbox.points[1].second, 0.001f)
        assertEquals(0f, hero.hitbox.points[2].first, 0.001f)
        assertEquals(-30f, hero.hitbox.points[2].second, 0.001f)
    }

    @Test
    fun testInfiniteForLoopStart() = runBlocking {
        // Count = 0 should execute as infinite loop until broken
        val loopStart = SerializedBlock(type = "for_loop_open", params = mapOf("count" to "0"))
        val ifOpen = SerializedBlock(type = "if_open", params = mapOf("left" to "{i}", "op" to ">=", "right" to "3"))
        val stop = SerializedBlock(type = "sim_stop")
        val ifClose = SerializedBlock(type = "if_close")
        val loopClose = SerializedBlock(type = "for_loop_close")

        val script = Script(
            id = "s_inf",
            name = "InfLoopTest",
            event = ScriptEvent.ON_START,
            blocks = listOf(loopStart, ifOpen, stop, ifClose, loopClose)
        )
        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())

        assertEquals("3", state.globalVars["i"])
    }

    @Test
    fun testTextInputVariableSyncOnTap() = runBlocking {
        val inputObj = SimObject(
            name = "input1",
            x = 0f, y = 0f, width = 200f, height = 48f, radius = 8f,
            color = Color.DarkGray,
            label = "HelloWorld123",
            isTextInput = true,
            targetVar = "text"
        )
        val btnObj = SimObject(
            name = "btn1",
            x = 0f, y = -100f, width = 100f, height = 40f, radius = 8f,
            color = Color.Blue,
            tapScriptId = "tap_btn"
        )
        val textCreateBlock = SerializedBlock(
            type = "sim_text",
            params = mapOf(
                "name" to "result_txt",
                "text" to "{text}",
                "x" to "0",
                "y" to "100"
            )
        )
        val tapScript = Script(
            id = "tap_btn",
            name = "TapScript",
            event = ScriptEvent.ON_TAP,
            eventTarget = "btn1",
            blocks = listOf(textCreateBlock)
        )
        val initialState = SimState(
            objects = mapOf("input1" to inputObj, "btn1" to btnObj),
            globalVars = mapOf("text" to "0") // Default before typing
        )

        val afterTapState = SimEngine.runTap("tap_btn", listOf(tapScript), initialState)
        val createdText = afterTapState.objects["result_txt"]
        assertNotNull("result_txt must be created", createdText)
        assertEquals("HelloWorld123", createdText!!.label)
        assertEquals("HelloWorld123", afterTapState.globalVars["text"])
    }

    @Test
    fun testSimClearFocusExecution() = runBlocking {
        val clearFocusBlock = SerializedBlock(type = "sim_clear_focus")
        val script = Script(
            id = "s_focus",
            name = "ClearFocusScript",
            event = ScriptEvent.ON_START,
            blocks = listOf(clearFocusBlock)
        )
        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList<ProjectVar>())
        assertTrue("clearFocusTrigger must be incremented", state.clearFocusTrigger > 0L)
        assertTrue(state.log.any { it.contains("Снят фокус") })
    }

    @Test
    fun testMultilineTextInputCreation() = runBlocking {
        val inputBlock = SerializedBlock(
            type = "sim_text_input",
            params = mapOf(
                "name" to "bio_input",
                "text" to "Line 1\nLine 2",
                "multiline" to "true",
                "var" to "bio_var"
            )
        )
        val script = Script(
            id = "s_multi",
            name = "MultiInputScript",
            event = ScriptEvent.ON_START,
            blocks = listOf(inputBlock)
        )
        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList<ProjectVar>())
        val obj = state.objects["bio_input"]
        assertNotNull(obj)
        assertEquals(true, obj!!.multiline)
        assertEquals(true, obj.isTextInput)
        assertEquals("button", obj.inputTrigger)
        assertEquals("Line 1\nLine 2", state.globalVars["bio_var"])
    }

    @Test
    fun testCustomFunctionExecution() = runBlocking {
        // Создаем функцию "multiply" с параметрами x, y и блоком return_val {x} * {y}
        val returnBlock = SerializedBlock(
            type = "return_val",
            params = mapOf("value" to "{x} * {y}")
        )
        val funcScript = Script(
            id = "f_mult",
            name = "multiply",
            event = ScriptEvent.FUNCTION,
            functionParams = listOf("x", "y"),
            blocks = listOf(returnBlock)
        )

        // Главный скрипт: вызывает multiply(6, 7) и сохраняет в ans
        val callBlock = SerializedBlock(
            type = "call_func",
            params = mapOf(
                "name" to "multiply",
                "args" to "6, 7",
                "return_var" to "ans"
            )
        )
        val mainScript = Script(
            id = "s_main",
            name = "Main",
            event = ScriptEvent.ON_START,
            blocks = listOf(callBlock)
        )

        val state = SimEngine.run(
            scripts = listOf(funcScript, mainScript),
            globalVarDefs = listOf(ProjectVar("ans", VarScope.GLOBAL, "0"))
        )

        assertEquals("42", state.globalVars["ans"])
        assertTrue(state.log.any { it.contains("Вызов «multiply»") })
    }

    @Test
    fun testCustomFunctionInExpression() = runBlocking {
        // Функция "addFive" с параметром val и блоком return_val {val} + 5
        val returnBlock = SerializedBlock(
            type = "return_val",
            params = mapOf("value" to "{val} + 5")
        )
        val funcScript = Script(
            id = "f_add5",
            name = "addFive",
            event = ScriptEvent.FUNCTION,
            functionParams = listOf("val"),
            blocks = listOf(returnBlock)
        )

        // Главный скрипт: присваивает переменной res значение вызова $addFive(20)
        val setVarBlock = SerializedBlock(
            type = "set_var",
            params = mapOf(
                "name" to "res",
                "value" to "\$addFive(20)"
            )
        )
        val mainScript = Script(
            id = "s_main2",
            name = "Main2",
            event = ScriptEvent.ON_START,
            blocks = listOf(setVarBlock)
        )

        val state = SimEngine.run(
            scripts = listOf(funcScript, mainScript),
            globalVarDefs = listOf(ProjectVar("res", VarScope.GLOBAL, "0"))
        )

        assertEquals("25", state.globalVars["res"])
    }

    @Test
    fun testCameraFollowAndUiTags() = runBlocking {
        val player = SerializedBlock(type = "sim_create", params = mapOf("name" to "player", "x" to "100", "y" to "50"))
        val hpBar = SerializedBlock(type = "sim_create", params = mapOf("name" to "hp_bar", "x" to "0", "y" to "200"))
        val tagHp = SerializedBlock(type = "set_tag", params = mapOf("object" to "hp_bar", "tag" to "#UI"))
        val createCam = SerializedBlock(
            type = "sim_camera",
            params = mapOf(
                "name" to "cam1",
                "target" to "player",
                "smoothing" to "1.0",
                "ui_tags" to "#UI, hud"
            )
        )
        val script = Script(
            id = "s_cam",
            name = "CamScript",
            event = ScriptEvent.ON_START,
            blocks = listOf(player, hpBar, tagHp, createCam)
        )

        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())
        val cam = state.camera
        assertNotNull("Camera must be created", cam)
        assertTrue("Camera must contain ui tag", cam!!.uiTags.contains("UI") || cam.uiTags.contains("ui"))

        // Tick camera
        val tickedState = SimEngine.tickCamera(state)
        val tickedCam = tickedState.camera
        assertNotNull("Ticked camera must exist", tickedCam)
        assertEquals(-100f, tickedCam!!.offsetX, 0.001f)
        assertEquals(50f, tickedCam.offsetY, 0.001f)
    }

    @Test
    fun testCameraZoom() = runBlocking {
        val createCam = SerializedBlock(
            type = "sim_camera",
            params = mapOf("name" to "cam1", "target" to "player", "smoothing" to "1.0")
        )
        val zoomBlock = SerializedBlock(
            type = "camera_zoom",
            params = mapOf("name" to "cam1", "zoom" to "2.5", "smoothing" to "1.0")
        )
        val script = Script(
            id = "s_zoom",
            name = "ZoomScript",
            event = ScriptEvent.ON_START,
            blocks = listOf(createCam, zoomBlock)
        )

        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())
        assertNotNull("Camera must exist", state.camera)
        assertEquals(2.5f, state.camera!!.targetZoom, 0.001f)
        assertEquals(2.5f, state.camera!!.zoom, 0.001f)
    }

    @Test
    fun testTapDuringMovementDoesNotRevertPositionOrCamera() = runBlocking {
        // Player moves to x = 200, camera follows player
        val player = SimObject(name = "player", x = 100f, y = 0f, width = 50f, height = 50f, radius = 0f, color = Color.White)
        val btn = SimObject(name = "btn", x = 0f, y = 0f, width = 50f, height = 50f, radius = 0f, color = Color.White, tapScriptId = "tap_btn")
        val initialCam = SimCamera(name = "cam1", enabled = true, targetName = "player", offsetX = -100f)
        var liveState = SimState(
            objects = mapOf("player" to player, "btn" to btn),
            camera = initialCam
        )

        val resizeBtnBlock = SerializedBlock(type = "sim_resize", params = mapOf("name" to "btn", "width" to "80", "height" to "80"))
        val tapScript = Script(id = "tap_btn", name = "TapBtn", event = ScriptEvent.ON_TAP, blocks = listOf(resizeBtnBlock))

        // While tap is executing, liveState has already moved player to x = 150 and camera to offsetX = -150
        val movedPlayer = player.copy(x = 150f)
        val movedCam = initialCam.copy(offsetX = -150f)
        liveState = liveState.copy(
            objects = mapOf("player" to movedPlayer, "btn" to btn),
            camera = movedCam
        )

        var emittedState: SimState? = null
        val finalState = SimEngine.runTap(
            scriptId = "tap_btn",
            scripts = listOf(tapScript),
            currentState = liveState,
            onUpdate = { emittedState = it },
            getLatestState = { liveState }
        )

        // Verifications:
        // 1. Button resized to 80x80
        assertEquals(80f, finalState.objects["btn"]?.width)
        assertEquals(80f, finalState.objects["btn"]?.height)

        // 2. Player position was NOT reverted to 100, remained 150
        assertEquals(150f, finalState.objects["player"]?.x)

        // 3. Camera was NOT reverted to -100, remained -150
        assertEquals(-150f, finalState.camera?.offsetX)

        // 4. Intermediate onUpdate also preserved live player position and camera
        assertNotNull(emittedState)
        assertEquals(150f, emittedState?.objects?.get("player")?.x)
        assertEquals(-150f, emittedState?.camera?.offsetX)
        assertEquals(80f, emittedState?.objects?.get("btn")?.width)
    }

    @Test
    fun testSimRestoreCollision() = runBlocking {
        val box = SerializedBlock(type = "sim_create", params = mapOf("name" to "box", "x" to "0", "y" to "0"))
        val ignoreBlock = SerializedBlock(type = "sim_no_collision", params = mapOf("name" to "box", "ignore" to "player, #mobs"))
        val restorePlayerBlock = SerializedBlock(type = "sim_restore_collision", params = mapOf("name" to "box", "target" to "player"))

        val script1 = Script(id = "s_rc1", name = "RC1", event = ScriptEvent.ON_START, blocks = listOf(box, ignoreBlock, restorePlayerBlock))
        val state1 = SimEngine.run(scripts = listOf(script1), globalVarDefs = emptyList())

        val boxObj1 = state1.objects["box"]
        assertNotNull(boxObj1)
        assertFalse("player should no longer be in collisionIgnore", boxObj1!!.collisionIgnore.contains("player"))
        assertTrue("#mobs should still be in collisionIgnore", boxObj1.collisionIgnore.contains("#mobs"))

        val restoreAllBlock = SerializedBlock(type = "sim_restore_collision", params = mapOf("name" to "box", "target" to "all"))
        val script2 = Script(id = "s_rc2", name = "RC2", event = ScriptEvent.ON_START, blocks = listOf(box, ignoreBlock, restoreAllBlock))
        val state2 = SimEngine.run(scripts = listOf(script2), globalVarDefs = emptyList())

        val boxObj2 = state2.objects["box"]
        assertNotNull(boxObj2)
        assertTrue("collisionIgnore should be completely empty after restoring all", boxObj2!!.collisionIgnore.isEmpty())
    }

    @Test
    fun testSimAlpha() = runBlocking {
        val rect = SerializedBlock(type = "sim_create", params = mapOf("name" to "card", "x" to "0", "y" to "0"))
        val alphaBlock = SerializedBlock(type = "sim_alpha", params = mapOf("name" to "card", "alpha" to "0.35"))

        val script = Script(id = "s_alpha", name = "AlphaScript", event = ScriptEvent.ON_START, blocks = listOf(rect, alphaBlock))
        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())

        val cardObj = state.objects["card"]
        assertNotNull(cardObj)
        assertEquals(0.35f, cardObj!!.alpha, 0.001f)
        assertEquals(0.35f, cardObj.spriteAlpha, 0.001f)
    }

    @Test
    fun testJumpOverBoxSequenceWithCameraZoomAndCollision() = runBlocking {
        val createCam = SerializedBlock(type = "sim_camera", params = mapOf("name" to "Гг", "target" to "гг", "smoothing" to "0.1"))
        val initZoom = SerializedBlock(type = "camera_zoom", params = mapOf("name" to "Гг", "zoom" to "0.8", "smoothing" to "1.0"))
        val hero = SerializedBlock(type = "sim_create", params = mapOf("name" to "гг", "x" to "0", "y" to "0"))
        val box = SerializedBlock(type = "sim_create", params = mapOf("name" to "ящ", "x" to "0", "y" to "100"))
        val button = SerializedBlock(type = "sim_create", params = mapOf("name" to "п", "x" to "200", "y" to "-200"))

        val onStartScript = Script(
            id = "s_start", name = "Start", event = ScriptEvent.ON_START,
            blocks = listOf(hero, box, button, createCam, initZoom)
        )

        val tapBlocks = listOf(
            SerializedBlock(type = "sim_touch_disable", params = mapOf("name" to "п")),
            SerializedBlock(type = "camera_zoom", params = mapOf("name" to "Гг", "zoom" to "1.0", "smoothing" to "1.0")),
            SerializedBlock(type = "sim_alpha", params = mapOf("name" to "ящ", "alpha" to "0.5")),
            SerializedBlock(type = "sim_no_collision", params = mapOf("name" to "ящ", "ignore" to "гг")),
            SerializedBlock(type = "wait_open", params = mapOf("seconds" to "0.05", "count" to "1"), pairId = "w1"),
            SerializedBlock(type = "camera_zoom", params = mapOf("name" to "Гг", "zoom" to "0.8", "smoothing" to "1.0")),
            SerializedBlock(type = "sim_restore_collision", params = mapOf("name" to "ящ", "target" to "гг")),
            SerializedBlock(type = "sim_alpha", params = mapOf("name" to "ящ", "alpha" to "1.0")),
            SerializedBlock(type = "wait_close", pairId = "w1"),
            SerializedBlock(type = "sim_touch_enable", params = mapOf("name" to "п"))
        )

        val tapScript = Script(
            id = "s_tap", name = "Tap", event = ScriptEvent.ON_TAP, eventTarget = "п",
            blocks = tapBlocks
        )

        var liveState = SimEngine.run(scripts = listOf(onStartScript, tapScript), globalVarDefs = emptyList())
        assertEquals(0.8f, liveState.camera!!.zoom, 0.001f)

        // Run tap script with live simulation tracking
        val endState = SimEngine.runTap(
            scriptId = "s_tap",
            scripts = listOf(onStartScript, tapScript),
            currentState = liveState,
            onUpdate = { updated -> liveState = updated },
            getLatestState = { liveState }
        )

        assertEquals(0.8f, endState.camera!!.zoom, 0.001f)
        assertEquals(1.0f, endState.objects["ящ"]!!.alpha, 0.001f)
        assertTrue("Collision should be restored", endState.objects["ящ"]!!.collisionIgnore.isEmpty())
        assertTrue("Button touch should be enabled", endState.objects["п"]!!.touchEnabled)
    }

    @Test
    fun testJoystickControlByTag() {
        val hero = SimObject(name = "hero", x = 0f, y = 0f, width = 50f, height = 50f, radius = 0f, color = androidx.compose.ui.graphics.Color.Blue, tags = setOf("aim_tag"))
        val crosshair = SimObject(name = "crosshair", x = 10f, y = 20f, width = 20f, height = 20f, radius = 0f, color = androidx.compose.ui.graphics.Color.Red, tags = setOf("aim_tag"))
        val joy = JoystickState(name = "joy1", x = -200f, y = -200f, baseRadius = 100f, knobRadius = 40f, targetObject = "#aim_tag", speed = 10f, knobDx = 1f, knobDy = 0f, pointerId = 1L)

        val initialState = SimState(
            objects = mapOf("hero" to hero, "crosshair" to crosshair),
            joysticks = mapOf("joy1" to joy)
        )

        val updatedState = SimEngine.tickJoysticks(initialState)

        val updatedHero = updatedState.objects["hero"]!!
        val updatedCrosshair = updatedState.objects["crosshair"]!!

        assertEquals(10f, updatedHero.x, 0.001f)
        assertEquals(0f, updatedHero.y, 0.001f)

        assertEquals(20f, updatedCrosshair.x, 0.001f)
        assertEquals(20f, updatedCrosshair.y, 0.001f)
    }

    @Test
    fun testSetTagRobustness() = runBlocking {
        val script = Script(
            id = "s_start",
            name = "Start",
            event = ScriptEvent.ON_START,
            blocks = listOf(
                SerializedBlock(type = "sim_create", params = mapOf("name" to "b1", "x" to "0", "y" to "0", "width" to "50", "height" to "50", "radius" to "0", "color" to "#FFFFFF")),
                SerializedBlock(type = "set_tag", params = mapOf("object" to "b1", "tag" to "##custom_tag, #extra_tag"))
            )
        )

        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())
        val obj = state.objects["b1"]!!

        assertTrue("Tags should contain custom_tag", "custom_tag" in obj.tags)
        assertTrue("Tags should contain extra_tag", "extra_tag" in obj.tags)

        // Matching with #custom_tag should find the object
        val matched = SimEngine.getMatchingObjects("#custom_tag", state.objects)
        assertEquals(1, matched.size)
        assertEquals("b1", matched[0].first)
    }

    @Test
    fun testScreenShakeAndFlashBlocks() = runBlocking {
        val script = Script(
            id = "s_effects",
            name = "Effects",
            event = ScriptEvent.ON_START,
            blocks = listOf(
                SerializedBlock(type = "screen_shake", params = mapOf("intensity" to "15", "duration" to "0.5")),
                SerializedBlock(type = "screen_flash", params = mapOf("color" to "#FF0000", "duration" to "0.8"))
            )
        )

        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())
        assertEquals(15f, state.screenShake.intensity, 0.001f)
        assertEquals(0.5f, state.screenShake.duration, 0.001f)
        assertEquals(0.8f, state.screenFlash.duration, 0.001f)
    }

    @Test
    fun testParticleEmitterAndBurstBlocks() = runBlocking {
        val script = Script(
            id = "s_part",
            name = "Particles",
            event = ScriptEvent.ON_START,
            blocks = listOf(
                SerializedBlock(type = "particle_emitter", params = mapOf("name" to "fire_emitter", "x" to "100", "y" to "200", "rate" to "30", "speed" to "50")),
                SerializedBlock(type = "particle_emitter_stop", params = mapOf("name" to "fire_emitter")),
                SerializedBlock(type = "particle_burst", params = mapOf("x" to "50", "y" to "50", "count" to "10", "speed" to "100"))
            )
        )

        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())
        assertNull("Stopped emitter should be removed from active emitters", state.particleEmitters["fire_emitter"])
        assertEquals(10, state.particles.size)
    }

    @Test
    fun testCameraBoundsAndToggle() = runBlocking {
        val script = Script(
            id = "s_cam",
            name = "CamBounds",
            event = ScriptEvent.ON_START,
            blocks = listOf(
                SerializedBlock(type = "sim_camera", params = mapOf("name" to "main_cam", "target" to "hero", "smoothing" to "0.5")),
                SerializedBlock(type = "camera_bounds", params = mapOf("name" to "main_cam", "minX" to "-100", "maxX" to "100", "minY" to "-200", "maxY" to "200")),
                SerializedBlock(type = "camera_toggle", params = mapOf("name" to "main_cam", "enabled" to "false"))
            )
        )

        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())
        val cam = state.camera
        assertNotNull(cam)
        assertFalse(cam!!.enabled)
        assertEquals(-100f, cam.boundMinX!!, 0.001f)
        assertEquals(100f, cam.boundMaxX!!, 0.001f)
        assertEquals(-200f, cam.boundMinY!!, 0.001f)
        assertEquals(200f, cam.boundMaxY!!, 0.001f)
    }

    @Test
    fun testPhysicsMoveAndImpulse() = runBlocking {
        val script = Script(
            id = "s_phys",
            name = "PhysicsMove",
            event = ScriptEvent.ON_START,
            blocks = listOf(
                SerializedBlock(type = "sim_create", params = mapOf("name" to "car", "x" to "0", "y" to "0", "width" to "40", "height" to "20", "color" to "#FFCC00")),
                SerializedBlock(type = "sim_physics", params = mapOf("name" to "car", "gravity" to "0", "static" to "false", "mass" to "2")),
                SerializedBlock(type = "physics_impulse", params = mapOf("name" to "car", "vx" to "10", "vy" to "5")),
                SerializedBlock(type = "physics_move", params = mapOf("name" to "car", "speed" to "5", "turn" to "90", "friction" to "1"))
            )
        )

        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())
        val car = state.objects["car"]!!
        val body = car.physicsBody!!
        assertEquals(90f, car.rotation, 0.001f)
        assertTrue("Car should have positive X velocity from impulse and move", body.velocityX > 0)
    }

    @Test
    fun testPhysicsNoCollisionWithTags() = runBlocking {
        val script = Script(
            id = "s_nocoll",
            name = "NoColl",
            event = ScriptEvent.ON_START,
            blocks = listOf(
                SerializedBlock(type = "sim_create", params = mapOf("name" to "player", "x" to "0", "y" to "0", "width" to "50", "height" to "50", "color" to "#0000FF")),
                SerializedBlock(type = "sim_physics", params = mapOf("name" to "player", "static" to "false", "gravity" to "0")),
                SerializedBlock(type = "sim_create", params = mapOf("name" to "ghost", "x" to "0", "y" to "0", "width" to "50", "height" to "50", "color" to "#FFFFFF")),
                SerializedBlock(type = "sim_physics", params = mapOf("name" to "ghost", "static" to "false", "gravity" to "0")),
                SerializedBlock(type = "set_tag", params = mapOf("object" to "ghost", "tag" to "#ghost_tag")),
                SerializedBlock(type = "sim_no_collision", params = mapOf("name" to "player", "ignore" to "#ghost_tag"))
            )
        )

        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())
        val player = state.objects["player"]!!
        assertTrue("Player should ignore #ghost_tag", "#ghost_tag" in player.collisionIgnore)

        val (nextState, newCols, _) = SimEngine.physicsTick(state)
        assertTrue("No collision should be detected between player and ghost with tag", newCols.isEmpty())
    }

    @Test
    fun testSimRotateModes() = runBlocking {
        val script = Script(
            id = "s_rot",
            name = "Rotate",
            event = ScriptEvent.ON_START,
            blocks = listOf(
                SerializedBlock(type = "sim_create", params = mapOf("name" to "obj1", "x" to "0", "y" to "0", "width" to "50", "height" to "50", "color" to "#FFFFFF")),
                SerializedBlock(type = "sim_rotate", params = mapOf("name" to "obj1", "angle" to "45", "mode" to "step")),
                SerializedBlock(type = "sim_rotate", params = mapOf("name" to "obj1", "angle" to "30", "mode" to "step")),
                SerializedBlock(type = "sim_rotate", params = mapOf("name" to "obj1", "angle" to "180", "mode" to "instant"))
            )
        )

        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = emptyList())
        val obj = state.objects["obj1"]!!
        assertEquals(180f, obj.rotation, 0.001f)
    }

    @Test
    fun testStopScriptBlock() = runBlocking {
        val script = Script(
            id = "s_stop",
            name = "StopScript",
            event = ScriptEvent.ON_START,
            blocks = listOf(
                SerializedBlock(type = "set_var", params = mapOf("name" to "score", "value" to "10")),
                SerializedBlock(type = "sim_stop"),
                SerializedBlock(type = "set_var", params = mapOf("name" to "score", "value" to "999"))
            )
        )

        val state = SimEngine.run(scripts = listOf(script), globalVarDefs = listOf(ProjectVar(name = "score", value = "0", scope = VarScope.GLOBAL)))
        assertEquals("10", state.globalVars["score"])
    }

    @Test
    fun testDirectionalJoystickRotation() {
        val player = SimObject(name = "player", x = 0f, y = 0f, width = 50f, height = 50f, radius = 0f, color = androidx.compose.ui.graphics.Color.Green)
        val joy = JoystickState(name = "joy1", targetObject = "player", directional = true, speed = 5f, knobDx = 1f, knobDy = 0f, pointerId = 1L)

        val state = SimState(
            objects = mapOf("player" to player),
            joysticks = mapOf("joy1" to joy)
        )

        val updated = SimEngine.tickJoysticks(state)
        val updatedPlayer = updated.objects["player"]!!

        assertEquals(90f, updatedPlayer.rotation, 0.001f)
        assertEquals(5f, updatedPlayer.x, 0.001f)
    }

    @Test
    fun testMultipleTapsIncrementVariable() = runBlocking {
        val tapScript = Script(
            id = "s_tap_clicker",
            name = "OnClick",
            event = ScriptEvent.ON_TAP,
            blocks = listOf(
                SerializedBlock(type = "set_var", params = mapOf("name" to "clicks", "value" to "clicks + 1"))
            )
        )

        val btn = SerializedBlock(
            type = "sim_button",
            params = mapOf("name" to "click_btn", "text" to "Click me")
        )

        // Начальный запуск симуляции
        var state = SimEngine.run(
            scripts = listOf(tapScript),
            locationBlocks = listOf(btn),
            globalVarDefs = listOf(ProjectVar("clicks", VarScope.GLOBAL, "0"))
        )
        assertEquals("0", state.globalVars["clicks"])

        // Клик 1
        state = SimEngine.runTap("s_tap_clicker", listOf(tapScript), state)
        assertEquals("1", state.globalVars["clicks"])

        // Клик 2
        state = SimEngine.runTap("s_tap_clicker", listOf(tapScript), state)
        assertEquals("2", state.globalVars["clicks"])

        // Клик 3
        state = SimEngine.runTap("s_tap_clicker", listOf(tapScript), state)
        assertEquals("3", state.globalVars["clicks"])

        // Клик 4
        state = SimEngine.runTap("s_tap_clicker", listOf(tapScript), state)
        assertEquals("4", state.globalVars["clicks"])
    }

    @Test
    fun testTableIncrementOperations() = runBlocking {
        val tapScript = Script(
            id = "s_tap_tbl",
            name = "OnTblClick",
            event = ScriptEvent.ON_TAP,
            blocks = listOf(
                SerializedBlock(type = "table_set", params = mapOf("table" to "player_data", "key" to "score", "value" to "[player_data.score] + 10"))
            )
        )

        var state = SimEngine.run(
            scripts = listOf(tapScript),
            globalVarDefs = emptyList()
        )
        state = state.copy(tables = mapOf("player_data" to mapOf("score" to "100")))

        // Клик 1: 100 + 10 = 110
        state = SimEngine.runTap("s_tap_tbl", listOf(tapScript), state)
        assertEquals("110", state.tables["player_data"]?.get("score"))

        // Клик 2: 110 + 10 = 120
        state = SimEngine.runTap("s_tap_tbl", listOf(tapScript), state)
        assertEquals("120", state.tables["player_data"]?.get("score"))
    }

    @Test
    fun testExactUserClickerProject() = runBlocking {
        val onStartScript = Script(
            id = "99c3014e-2168-4213-8fd9-83133c627a58",
            name = "Скрипт 1",
            event = ScriptEvent.ON_START,
            blocks = listOf(
                SerializedBlock(type = "sim_create", params = mapOf("name" to "rect1", "x" to "0", "y" to "0", "width" to "250", "height" to "250")),
                SerializedBlock(type = "set_var", params = mapOf("name" to "{clicks}", "value" to "0")),
                SerializedBlock(type = "sim_text", params = mapOf("name" to "text1", "text" to "Кликай", "x" to "0", "y" to "0"))
            )
        )

        val onTapScript = Script(
            id = "05356120-f349-4418-b5e4-f5d362f65795",
            name = "клик",
            event = ScriptEvent.ON_TAP,
            eventTarget = "rect1",
            localVars = listOf(ProjectVar("clicks", VarScope.LOCAL, "0")),
            blocks = listOf(
                SerializedBlock(type = "sim_resize", params = mapOf("name" to "rect1", "width" to "256", "height" to "256")),
                SerializedBlock(type = "set_var", params = mapOf("name" to "{clicks}", "value" to "{clicks} + 1")),
                SerializedBlock(type = "sim_resize", params = mapOf("name" to "rect1", "width" to "250", "height" to "250")),
                SerializedBlock(type = "sim_update_text", params = mapOf("name" to "text1", "text" to "{clicks}"))
            )
        )

        val scripts = listOf(onStartScript, onTapScript)

        var state = SimEngine.run(
            scripts = scripts,
            globalVarDefs = listOf(ProjectVar("clicks", VarScope.GLOBAL, "0"))
        )

        assertEquals("0", state.globalVars["clicks"])

        // Клик 1
        state = SimEngine.runTap("05356120-f349-4418-b5e4-f5d362f65795", scripts, state)
        assertEquals("1", state.globalVars["clicks"])
        assertEquals("1", state.objects["text1"]?.label)

        // Клик 2
        state = SimEngine.runTap("05356120-f349-4418-b5e4-f5d362f65795", scripts, state)
        assertEquals("2", state.globalVars["clicks"])
        assertEquals("2", state.objects["text1"]?.label)

        // Клик 3
        state = SimEngine.runTap("05356120-f349-4418-b5e4-f5d362f65795", scripts, state)
        assertEquals("3", state.globalVars["clicks"])
        assertEquals("3", state.objects["text1"]?.label)
    }

    @Test
    fun collisionVars_useDotDecimal_evenOnRussianLocale() = runBlocking {
        val saved = java.util.Locale.getDefault()
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ru-RU"))
        try {
            val script = Script("c", "Hit", event = ScriptEvent.ON_COLLISION, eventTarget = "a", blocks = listOf(
                SerializedBlock("set_var", mapOf("name" to "half", "value" to "{collision_x} / 2"))
            ))
            val state = SimState(objects = mapOf(
                "a" to SimObject(name = "a", x = 0f, y = 0f, width = 10f, height = 10f, radius = 0f, color = Color.Red),
                "b" to SimObject(name = "b", x = 12.5f, y = 0f, width = 10f, height = 10f, radius = 0f, color = Color.Red)
            ))
            val result = SimEngine.runCollision("c", listOf(script), state, otherName = "b", selfName = "a")
            assertEquals(6.25, result.globalVars["half"]!!.toDouble(), 0.001)
        } finally {
            java.util.Locale.setDefault(saved)
        }
    }

    @Test
    fun sceneSwitchInsideFunction_stopsCallerAndIsReported() = runBlocking {
        val fn = Script("f", "ToEnd", event = ScriptEvent.FUNCTION, blocks = listOf(
            SerializedBlock("scene_switch", mapOf("scene" to "End"))
        ))
        val main = Script("m", "Main", blocks = listOf(
            SerializedBlock("call_func", mapOf("name" to "ToEnd", "args" to "", "return_var" to "")),
            SerializedBlock("set_var", mapOf("name" to "after", "value" to "1"))
        ))
        val state = SimEngine.run(listOf(main, fn), emptyList())
        assertEquals("End", state.pendingSceneSwitch)
        assertNull("скрипт продолжил работу после перехода", state.globalVars["after"])
    }
}
