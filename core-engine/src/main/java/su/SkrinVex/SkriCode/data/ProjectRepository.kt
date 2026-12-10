package su.SkrinVex.SkriCode.data

import android.content.Context
import java.io.File

/** Хранилище проектов: один JSON-файл на проект в filesDir/projects. */
object ProjectRepository {
    private fun dir(ctx: Context) = File(ctx.filesDir, "projects").also { it.mkdirs() }

    fun save(ctx: Context, project: ScriptProject) {
        val target = File(dir(ctx), "${project.id}.json")
        // Пишем во временный файл и переименовываем — чтобы падение посреди записи
        // не оставило проект обрезанным.
        val tmp = File(target.parentFile, "${project.id}.json.tmp")
        tmp.writeText(ProjectJson.encode(project.normalize()))
        if (!tmp.renameTo(target)) {
            target.writeText(tmp.readText()); tmp.delete()
        }
    }

    fun load(ctx: Context, id: String): ScriptProject? {
        val f = File(dir(ctx), "$id.json")
        if (!f.exists()) return null
        return runCatching { ProjectJson.decode(f.readText()) }
            .onFailure { android.util.Log.w("SkriCode", "Не удалось прочитать проект $id", it) }
            .getOrNull()
    }

    fun list(ctx: Context): List<ScriptProject> =
        dir(ctx).listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.mapNotNull { f -> runCatching { ProjectJson.decode(f.readText()) }.getOrNull() }
            ?: emptyList()

    fun delete(ctx: Context, id: String) = File(dir(ctx), "$id.json").delete()
}
