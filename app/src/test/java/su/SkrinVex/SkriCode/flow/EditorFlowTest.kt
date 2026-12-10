package su.SkrinVex.SkriCode.flow

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import su.SkrinVex.SkriCode.data.ProjectRepository
import su.SkrinVex.SkriCode.data.ScriptProject
import su.SkrinVex.SkriCode.ui.editor.EditorViewModel
import java.time.Duration

/**
 * Сценарий редактора: открыть проект → добавить блок → настроить → автосохранение →
 * запуск симуляции → объект появился на сцене.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EditorFlowTest {
    private val ctx: Application = ApplicationProvider.getApplicationContext()
    private lateinit var vm: EditorViewModel

    /** Прокручивает главный looper, пока [cond] не станет true (или не истечёт таймаут). */
    private fun pumpUntil(timeoutMs: Long = 5000, cond: () -> Boolean) {
        val looper = shadowOf(Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!cond() && System.currentTimeMillis() < deadline) {
            looper.idleFor(Duration.ofMillis(50))
            Thread.sleep(5)
        }
    }

    @After
    fun tearDown() {
        if (::vm.isInitialized) vm.stopPhysics()
    }

    @Test
    fun addBlock_autosaves_andRunsInSimulation() {
        ProjectRepository.save(ctx, ScriptProject(id = "p1", name = "Флоу"))
        vm = EditorViewModel(ctx)
        vm.loadProject("p1")
        assertEquals("Флоу", vm.state.value.projectName)

        vm.addBlock("sim_create")
        vm.updateParam(0, "name", "hero")
        vm.updateParam(0, "x", "40")
        assertEquals(1, vm.state.value.activeBlocks.size)

        // Автосохранение с debounce 500 мс
        pumpUntil {
            ProjectRepository.load(ctx, "p1")?.scenes?.firstOrNull()?.scripts?.firstOrNull()?.blocks?.size == 1
        }
        val saved = ProjectRepository.load(ctx, "p1")!!.scenes!!.first().scripts.first().blocks.single()
        assertEquals("sim_create", saved.type)
        assertEquals("hero", saved.params["name"])

        vm.runSim()
        assertTrue("ошибки валидации: ${vm.state.value.validationErrors}", vm.state.value.validationErrors.isEmpty())
        pumpUntil { vm.simState.value?.objects?.containsKey("hero") == true }

        val hero = vm.simState.value?.objects?.get("hero")
        assertNotNull("объект hero не появился в симуляции", hero)
        assertEquals(40f, hero!!.x, 0.01f)
    }

    @Test
    fun pairedBlock_isAddedWithClosingBlock_andRemovedTogether() {
        ProjectRepository.save(ctx, ScriptProject(id = "p2", name = "Пары"))
        vm = EditorViewModel(ctx)
        vm.loadProject("p2")

        vm.addBlock("if_open")
        val types = vm.state.value.activeBlocks.map { it.type }
        assertEquals(listOf("if_open", "else_block", "if_close"), types)

        vm.removeBlock(vm.state.value.activeBlocks.first().id)
        assertTrue(vm.state.value.activeBlocks.isEmpty())
    }

    @Test
    fun undoRedo_restoresBlocksVarsAndScenes() {
        ProjectRepository.save(ctx, ScriptProject(id = "p3", name = "Отмена"))
        vm = EditorViewModel(ctx)
        vm.loadProject("p3")
        pumpUntil(300) { false }
        assertFalse(vm.canUndo.value)

        vm.addBlock("sim_create")
        pumpUntil { vm.canUndo.value }
        Thread.sleep(700) // следующий шаг — отдельной правкой, не склеенной с предыдущей
        vm.addVariable("score", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "1")
        pumpUntil { vm.state.value.globalVars.isNotEmpty() }
        Thread.sleep(700)
        vm.addScene("Уровень 2")
        pumpUntil { vm.state.value.scenes.size == 2 }

        vm.undo()
        assertEquals(1, vm.state.value.scenes.size)
        assertEquals(1, vm.state.value.globalVars.size)
        vm.undo()
        assertTrue(vm.state.value.globalVars.isEmpty())
        assertEquals(1, vm.state.value.activeBlocks.size)
        vm.undo()
        assertTrue(vm.state.value.activeBlocks.isEmpty())
        pumpUntil(300) { false }
        assertFalse(vm.canUndo.value)

        vm.redo(); vm.redo()
        assertEquals(1, vm.state.value.activeBlocks.size)
        assertEquals("score", vm.state.value.globalVars.single().name)
        pumpUntil(300) { false }
        assertTrue(vm.canRedo.value)

        // Новая правка после отмены сбрасывает redo
        vm.addBlock("sim_move")
        pumpUntil { !vm.canRedo.value }
        assertFalse(vm.canRedo.value)

        // История не переживает переоткрытие проекта
        vm.loadProject("p3")
        assertFalse(vm.canUndo.value)
    }

    @Test
    fun selectingSceneOrScript_isNotAnUndoStep() {
        ProjectRepository.save(ctx, ScriptProject(id = "p4", name = "Выбор"))
        vm = EditorViewModel(ctx)
        vm.loadProject("p4")
        vm.addScene("Б")
        pumpUntil { vm.canUndo.value }
        Thread.sleep(700)
        val first = vm.state.value.scenes.first().id
        val second = vm.state.value.scenes.last().id
        vm.selectScene(second)
        vm.selectScene(first)
        pumpUntil(300) { false }
        vm.undo() // отменяет добавление сцены, а не переключения
        assertEquals(1, vm.state.value.scenes.size)
    }

    @Test
    fun sceneSwitchInPreview_doesNotOverwriteProjectVarDefaults() {
        val sceneA = su.SkrinVex.SkriCode.data.Scene(id = "a", name = "Меню", scripts = listOf(
            su.SkrinVex.SkriCode.data.Script("sa", "Старт", blocks = listOf(
                su.SkrinVex.SkriCode.data.SerializedBlock(type = "set_var", params = mapOf("name" to "score", "value" to "42")),
                su.SkrinVex.SkriCode.data.SerializedBlock(type = "set_var", params = mapOf("name" to "tmp", "value" to "1")),
                su.SkrinVex.SkriCode.data.SerializedBlock(type = "scene_switch", params = mapOf("scene" to "Игра"))
            ))))
        val sceneB = su.SkrinVex.SkriCode.data.Scene(id = "b", name = "Игра")
        ProjectRepository.save(ctx, ScriptProject(id = "p5", name = "Сцены", scenes = listOf(sceneA, sceneB), activeSceneId = "a",
            globalVars = listOf(su.SkrinVex.SkriCode.data.ProjectVar("score", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "0"))))
        vm = EditorViewModel(ctx)
        vm.loadProject("p5")

        vm.runSim()
        // После перехода значение живёт в симуляции...
        pumpUntil { vm.simState.value?.globalVars?.get("score") == "42" && vm.simRunCount.value >= 2 }
        assertEquals("42", vm.simState.value?.globalVars?.get("score"))
        vm.stopPhysics()

        // ...но не попадает в проект: ни в редактор, ни в файл после автосохранения
        assertEquals(listOf("score" to "0"), vm.state.value.globalVars.map { it.name to it.value })
        vm.addBlock("comment") // любая правка, чтобы сработало автосохранение
        pumpUntil { ProjectRepository.load(ctx, "p5")!!.scenes.first().scripts.first().blocks.size == 4 }
        assertEquals(listOf("score" to "0"), ProjectRepository.load(ctx, "p5")!!.globalVars.map { it.name to it.value })
    }

    /**
     * Бесконечный таймер в стартовом скрипте раньше «замораживал» сцену: события касаний
     * не привязывались (скрипт никогда не завершался), а каждый шаг таймера откатывал
     * физику и удаления других скриптов к его старому снимку.
     */
    @Test
    fun endlessTimerInStartScript_keepsPhysicsTapsAndOtherScriptsLive() {
        fun blk(type: String, vararg p: Pair<String, String>, pair: String? = null) =
            su.SkrinVex.SkriCode.data.SerializedBlock(type = type, params = mapOf(*p), pairId = pair)
        val start = su.SkrinVex.SkriCode.data.Script("s1", "Старт", blocks = listOf(
            blk("sim_create", "name" to "box", "x" to "0", "y" to "0"),
            blk("sim_physics", "name" to "box", "gravity" to "-9.8"),
            blk("sim_create", "name" to "junk", "x" to "300", "y" to "300"),
            blk("sim_button", "name" to "btn", "text" to "Ок", "x" to "0", "y" to "-300"),
            blk("wait_open", "seconds" to "0.1", "count" to "0", pair = "w"),
            blk("set_var", "name" to "ticks", "value" to "{ticks} + 1"),
            blk("wait_close", pair = "w")
        ))
        val tap = su.SkrinVex.SkriCode.data.Script("s2", "Кнопка", event = su.SkrinVex.SkriCode.data.ScriptEvent.ON_TAP,
            eventTarget = "btn", blocks = listOf(
                blk("set_var", "name" to "score", "value" to "{score} + 10"),
                blk("sim_delete", "name" to "junk")
            ))
        val scene = su.SkrinVex.SkriCode.data.Scene(id = "s", name = "Сцена", scripts = listOf(start, tap))
        ProjectRepository.save(ctx, ScriptProject(id = "p6", name = "Таймер", scenes = listOf(scene), activeSceneId = "s",
            globalVars = listOf(
                su.SkrinVex.SkriCode.data.ProjectVar("score", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "0"),
                su.SkrinVex.SkriCode.data.ProjectVar("ticks", su.SkrinVex.SkriCode.data.VarScope.GLOBAL, "0"))))
        vm = EditorViewModel(ctx)
        vm.loadProject("p6")
        vm.runSim()

        pumpUntil { (vm.simState.value?.globalVars?.get("ticks")?.toDoubleOrNull() ?: 0.0) >= 5 }
        val sim = vm.simState.value!!
        assertNotNull("кнопка не получила скрипт касания", sim.objects["btn"]?.tapScriptId)
        assertTrue("физика откатывается таймером: y=${sim.objects["box"]?.y}", sim.objects["box"]!!.y < -20f)

        vm.handleTap("btn")
        pumpUntil { vm.simState.value?.globalVars?.get("score") == "10" }
        val ticksAfterTap = vm.simState.value!!.globalVars["ticks"]!!.toDouble()
        pumpUntil { vm.simState.value!!.globalVars["ticks"]!!.toDouble() >= ticksAfterTap + 3 }
        val after = vm.simState.value!!
        assertEquals("таймер затёр переменную другого скрипта", "10", after.globalVars["score"])
        assertFalse("таймер «воскресил» удалённый объект", after.objects.containsKey("junk"))
        assertTrue(after.errors.isEmpty())
    }

    @Test
    fun loopCounterI_isNotReportedAsUndeclared() {
        val script = su.SkrinVex.SkriCode.data.Script("s1", "Цикл", blocks = listOf(
            su.SkrinVex.SkriCode.data.SerializedBlock("for_loop_open", mapOf("count" to "3"), pairId = "f"),
            su.SkrinVex.SkriCode.data.SerializedBlock("sim_create", mapOf("name" to "box{i}", "x" to "{i} * 100")),
            su.SkrinVex.SkriCode.data.SerializedBlock("for_loop_close", pairId = "f")
        ))
        ProjectRepository.save(ctx, ScriptProject(id = "p7", name = "Цикл",
            scenes = listOf(su.SkrinVex.SkriCode.data.Scene(id = "s", name = "Сцена", scripts = listOf(script))), activeSceneId = "s"))
        vm = EditorViewModel(ctx)
        vm.loadProject("p7")
        vm.runSim()
        assertTrue("ошибки валидации: ${vm.state.value.validationErrors}", vm.state.value.validationErrors.isEmpty())
        pumpUntil { vm.simState.value?.objects?.containsKey("box2") == true }
        assertEquals(200f, vm.simState.value!!.objects["box2"]!!.x, 0.01f)
    }
}
