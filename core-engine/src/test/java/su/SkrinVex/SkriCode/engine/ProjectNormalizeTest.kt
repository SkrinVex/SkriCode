package su.SkrinVex.SkriCode.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import su.SkrinVex.SkriCode.data.Scene
import su.SkrinVex.SkriCode.data.ScriptProject
import su.SkrinVex.SkriCode.data.SerializedBlock
import su.SkrinVex.SkriCode.data.normalize

class ProjectNormalizeTest {
    @Test
    fun newProject_getsSceneWithDefaultScript() {
        val p = ScriptProject(id = "p1", name = "New").normalize()
        assertEquals(1, p.scenes.size)
        assertEquals("p1", p.activeSceneId)
        assertEquals(1, p.scenes.single().scripts.size)
    }

    @Test
    fun legacyBlocks_areMovedIntoDefaultScript() {
        val p = ScriptProject(id = "p1", name = "Old", blocks = listOf(SerializedBlock(type = "log"))).normalize()
        assertEquals(1, p.scenes.single().scripts.single().blocks.size)
    }

    @Test
    fun sceneWithoutScripts_getsDefaultScript() {
        val p = ScriptProject(id = "p1", name = "X", scenes = listOf(Scene(id = "s", name = "S", scripts = emptyList()))).normalize()
        assertEquals(1, p.scenes.single().scripts.size)
    }
}
