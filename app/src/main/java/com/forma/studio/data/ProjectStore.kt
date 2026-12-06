package com.forma.studio.data

import android.content.Context
import com.forma.studio.model.Project
import com.forma.studio.model.newId
import org.json.JSONObject
import java.io.File

class ProjectStore(context: Context) {
    private val dir: File = File(context.filesDir, "projects")

    init {
        dir.mkdirs()
    }

    fun list(): List<Project> {
        val files = dir.listFiles() ?: return emptyList()
        val result = ArrayList<Project>()
        for (f in files) {
            if (f.extension != "json") continue
            try {
                result.add(Project.fromJson(JSONObject(f.readText())))
            } catch (e: Exception) { }
        }
        result.sortByDescending { it.updated }
        return result
    }

    fun load(id: String): Project? {
        val f = File(dir, "$id.json")
        if (!f.exists()) return null
        return try {
            Project.fromJson(JSONObject(f.readText()))
        } catch (e: Exception) {
            null
        }
    }

    fun save(project: Project) {
        project.updated = System.currentTimeMillis()
        File(dir, project.id + ".json").writeText(project.toJson().toString())
    }

    fun delete(id: String) {
        File(dir, "$id.json").delete()
    }

    fun exportJson(project: Project): String = project.toJson().toString(2)

    fun importJson(text: String): Project? {
        return try {
            val p = Project.fromJson(JSONObject(text.trim()))
            p.id = newId()
            save(p)
            p
        } catch (e: Exception) {
            null
        }
    }
}

/** Небольшие настройки: какой слайд стоит на живых обоях и какой виджет что показывает. */
class StudioPrefs(context: Context) {
    private val sp = context.getSharedPreferences("forma", Context.MODE_PRIVATE)

    fun wallpaperTarget(): Pair<String, String>? {
        val p = sp.getString("wp_project", null)
        val s = sp.getString("wp_scene", null)
        return if (p != null && s != null) Pair(p, s) else null
    }

    fun setWallpaperTarget(projectId: String, sceneId: String) {
        sp.edit().putString("wp_project", projectId).putString("wp_scene", sceneId).apply()
    }

    fun widgetTarget(widgetId: Int): Pair<String, String>? {
        val p = sp.getString("w" + widgetId + "_p", null)
        val s = sp.getString("w" + widgetId + "_s", null)
        return if (p != null && s != null) Pair(p, s) else null
    }

    fun setWidgetTarget(widgetId: Int, projectId: String, sceneId: String) {
        sp.edit().putString("w" + widgetId + "_p", projectId).putString("w" + widgetId + "_s", sceneId).apply()
    }

    fun clearWidget(widgetId: Int) {
        sp.edit().remove("w" + widgetId + "_p").remove("w" + widgetId + "_s").apply()
    }
}
