package su.SkrinVex.SkriCode.flow

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import su.SkrinVex.SkriCode.data.ImportException
import su.SkrinVex.SkriCode.data.ProjectIO
import su.SkrinVex.SkriCode.data.ProjectVar
import su.SkrinVex.SkriCode.data.Scene
import su.SkrinVex.SkriCode.data.Script
import su.SkrinVex.SkriCode.data.ScriptProject
import su.SkrinVex.SkriCode.data.SerializedBlock
import su.SkrinVex.SkriCode.data.SoundAsset
import su.SkrinVex.SkriCode.data.SoundRepository
import su.SkrinVex.SkriCode.data.SpriteAsset
import su.SkrinVex.SkriCode.data.SpriteRepository
import su.SkrinVex.SkriCode.data.VarScope
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectIOTest {
    private val ctx: Application = ApplicationProvider.getApplicationContext()

    private fun sampleProject(id: String = "proj-1") = ScriptProject(
        id = id,
        name = "Экспорт",
        scenes = listOf(
            Scene(
                id = "scene-1", name = "Сцена 1",
                scripts = listOf(
                    Script(
                        id = "script-1", name = "Старт",
                        blocks = listOf(SerializedBlock(type = "sim_create", params = mapOf("name" to "hero", "x" to "10")))
                    )
                )
            )
        ),
        activeSceneId = "scene-1",
        globalVars = listOf(ProjectVar("score", VarScope.GLOBAL, "5")),
        sprites = listOf(SpriteAsset("hero", "hero.png", 32, 32)),
        sounds = listOf(SoundAsset("jump", "jump.wav", 100, 4))
    )

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            entries.forEach { (name, data) -> z.putNextEntry(ZipEntry(name)); z.write(data); z.closeEntry() }
        }
        return out.toByteArray()
    }

    @Test
    fun export_thenImport_restoresProjectAndAssets() {
        val project = sampleProject()
        val spriteBytes = byteArrayOf(1, 2, 3, 4, 5)
        val soundBytes = byteArrayOf(9, 8, 7)
        File(SpriteRepository.spritesDir(ctx, project.id), "hero.png").writeBytes(spriteBytes)
        File(SoundRepository.soundsDir(ctx, project.id), "jump.wav").writeBytes(soundBytes)

        val archive = ByteArrayOutputStream().also { ProjectIO.exportTo(ctx, project, it) }.toByteArray()

        // Удаляем ассеты, чтобы убедиться, что импорт восстанавливает их из архива
        SpriteRepository.spritesDir(ctx, project.id).deleteRecursively()
        SoundRepository.soundsDir(ctx, project.id).deleteRecursively()

        val imported = ProjectIO.importBytes(ctx, archive)
        assertEquals(project.id, imported.id)
        assertEquals(project.name, imported.name)
        assertEquals(project.globalVars, imported.globalVars)
        assertEquals(project.sprites, imported.sprites)
        assertEquals(project.sounds, imported.sounds)
        val block = imported.scenes!!.single().scripts.single().blocks.single()
        assertEquals("sim_create", block.type)
        assertEquals("hero", block.params["name"])

        assertArrayEquals(spriteBytes, File(SpriteRepository.spritesDir(ctx, project.id), "hero.png").readBytes())
        assertArrayEquals(soundBytes, File(SoundRepository.soundsDir(ctx, project.id), "jump.wav").readBytes())
    }

    @Test
    fun import_legacyPlainJson() {
        val json = """{"id":"old","name":"Старый","blocks":[{"type":"sim_create","params":{"name":"a"}}]}"""
        val p = ProjectIO.importBytes(ctx, json.toByteArray())
        assertEquals("old", p.id)
        assertEquals("Старый", p.name)
    }

    @Test
    fun import_legacyEnvelopeJson() {
        val json = """{"formatVersion":1,"project":{"id":"env","name":"Конверт"}}"""
        assertEquals("env", ProjectIO.importBytes(ctx, json.toByteArray()).id)
    }

    @Test
    fun import_newerFormat_isRejectedWithMessage() {
        val json = """{"formatVersion":999,"project":{"id":"x","name":"x"}}"""
        try {
            ProjectIO.importBytes(ctx, json.toByteArray()); fail("ожидалась ошибка")
        } catch (e: ImportException) {
            assertTrue(e.message!!.contains("новее") || e.message!!.contains("более новой"))
        }
    }

    @Test
    fun import_garbage_isRejected() {
        try {
            ProjectIO.importBytes(ctx, "not a project".toByteArray()); fail("ожидалась ошибка")
        } catch (e: ImportException) { /* ok */ }
    }

    @Test
    fun import_zipSlip_entryStaysInsideSpritesDir() {
        val json = """{"formatVersion":2,"project":{"id":"slip","name":"slip"}}"""
        val archive = zip(
            "project.json" to json.toByteArray(),
            "sprites/../../../evil.png" to byteArrayOf(1)
        )
        ProjectIO.importBytes(ctx, archive)
        val spritesDir = SpriteRepository.spritesDir(ctx, "slip")
        assertTrue(File(spritesDir, "evil.png").exists())
        assertFalse(File(ctx.filesDir, "evil.png").exists())
    }

    @Test
    fun import_zipFromNewerApp_isRejectedNotReportedAsCorrupted() {
        val newerArchive = zip("project.json" to """{"formatVersion":99,"project":{"id":"z","name":"z"}}""".toByteArray())
        val newerSchema = zip("project.json" to """{"formatVersion":2,"project":{"schemaVersion":99,"id":"z","name":"z"}}""".toByteArray())
        for (bytes in listOf(newerArchive, newerSchema)) {
            try {
                ProjectIO.importBytes(ctx, bytes); fail("ожидалась ошибка")
            } catch (e: ImportException) {
                assertTrue(e.message, e.message!!.contains("более новой версии"))
            }
        }
    }

    @Test
    fun import_zipWithoutProjectJson_isRejected() {
        try {
            ProjectIO.importBytes(ctx, zip("sprites/a.png" to byteArrayOf(1))); fail("ожидалась ошибка")
        } catch (e: ImportException) {
            assertTrue(e.message!!.contains("project.json"))
        }
    }

    @Test
    fun export_writesCurrentSchemaVersion() {
        val archive = ByteArrayOutputStream().also { ProjectIO.exportTo(ctx, sampleProject("v"), it) }.toByteArray()
        val json = java.util.zip.ZipInputStream(archive.inputStream()).use { z ->
            generateSequence { z.nextEntry }.first { it.name == "project.json" }; z.readBytes().toString(Charsets.UTF_8)
        }
        assertTrue(json, json.contains("\"schemaVersion\":${su.SkrinVex.SkriCode.data.ProjectMigrations.CURRENT_VERSION}"))
    }
}
