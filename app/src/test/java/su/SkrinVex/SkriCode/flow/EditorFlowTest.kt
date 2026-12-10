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
}
