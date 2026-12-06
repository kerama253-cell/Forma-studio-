package com.forma.studio.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import com.forma.studio.data.ProjectStore
import com.forma.studio.data.StudioPrefs
import com.forma.studio.model.Project
import com.forma.studio.model.Scene
import com.forma.studio.render.AppResolver
import com.forma.studio.render.NullResolver
import com.forma.studio.render.Resolver
import com.forma.studio.render.SceneRenderer

/** Живые обои: рисуют выбранный слайд проекта тем же движком, что и редактор. */
class StudioWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = StudioEngine()

    inner class StudioEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var isActive = false
        private var surfaceW = 0
        private var surfaceH = 0
        private var scene: Scene? = null
        private var resolver: Resolver = NullResolver
        private val startTime = System.currentTimeMillis()

        private val tick = object : Runnable {
            override fun run() {
                drawFrame()
                schedule()
            }
        }

        private fun reload() {
            val target = StudioPrefs(applicationContext).wallpaperTarget()
            var found: Scene? = null
            var project: Project? = null
            if (target != null) {
                project = ProjectStore(applicationContext).load(target.first)
                found = project?.slides?.firstOrNull { it.id == target.second }
            }
            scene = found
            resolver = AppResolver(applicationContext, project)
        }

        private fun schedule() {
            handler.removeCallbacks(tick)
            val s = scene
            if (!isActive || s == null) return
            if (s.hasAnimation()) {
                handler.postDelayed(tick, 33)
            } else if (s.hasClock()) {
                handler.postDelayed(tick, 20000)
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            isActive = visible
            if (visible) {
                reload()
                drawFrame()
                schedule()
            } else {
                handler.removeCallbacks(tick)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceW = width
            surfaceH = height
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            isActive = false
            handler.removeCallbacks(tick)
        }

        override fun onDestroy() {
            handler.removeCallbacks(tick)
            super.onDestroy()
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    val s = scene
                    if (s != null && surfaceW > 0 && surfaceH > 0) {
                        SceneRenderer.draw(canvas, s, surfaceW.toFloat(), surfaceH.toFloat(), System.currentTimeMillis() - startTime, resolver)
                    } else {
                        canvas.drawColor(Color.BLACK)
                    }
                }
            } catch (e: Exception) {
            } finally {
                if (canvas != null) holder.unlockCanvasAndPost(canvas)
            }
        }
    }
}
