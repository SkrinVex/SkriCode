package su.SkrinVex.SkriCode.flow

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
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
}
