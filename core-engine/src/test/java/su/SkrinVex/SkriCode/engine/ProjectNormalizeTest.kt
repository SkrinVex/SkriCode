package su.SkrinVex.SkriCode.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import su.SkrinVex.SkriCode.data.ProjectVar
import su.SkrinVex.SkriCode.data.Scene
import su.SkrinVex.SkriCode.data.Script
import su.SkrinVex.SkriCode.data.ScriptProject
import su.SkrinVex.SkriCode.data.VarScope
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
    fun sceneWithoutScripts_getsDefaultScript() {
        val p = ScriptProject(id = "p1", name = "X", scenes = listOf(Scene(id = "s", name = "S", scripts = emptyList()))).normalize()
        assertEquals(1, p.scenes.single().scripts.size)
    }

    @Test
    fun danglingActiveScene_fallsBackToFirst() {
        val p = ScriptProject(id = "p1", name = "X", activeSceneId = "nope",
            scenes = listOf(Scene(id = "a", name = "A"), Scene(id = "b", name = "B"))).normalize()
        assertEquals("a", p.activeSceneId)
    }

    @Test
    fun localVarShadowingGlobal_isRemoved() {
        val p = ScriptProject(id = "p1", name = "X",
            globalVars = listOf(ProjectVar("score", VarScope.GLOBAL)),
            scenes = listOf(Scene(id = "a", name = "A", scripts = listOf(Script("s", "S",
                localVars = listOf(ProjectVar("score", VarScope.LOCAL), ProjectVar("tmp", VarScope.LOCAL))))))
        ).normalize()
        assertEquals(listOf("tmp"), p.scenes.single().scripts.single().localVars!!.map { it.name })
    }

    @Test
    fun isIdempotent() {
        val once = ScriptProject(id = "p1", name = "X").normalize()
        assertEquals(once, once.normalize())
    }
}
