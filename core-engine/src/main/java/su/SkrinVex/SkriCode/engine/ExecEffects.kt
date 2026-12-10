package su.SkrinVex.SkriCode.engine

import su.SkrinVex.SkriCode.engine.compiler.CompiledBlock
import su.SkrinVex.SkriCode.engine.SimEngine.parseColor

/** Визуальные эффекты: текстуры, анимация спрайтов, частицы, тряска/вспышка, камера. Возвращает false, если инструкция не из этой группы. */
internal suspend fun ExecContext.execEffectOp(inst: CompiledBlock): Boolean {
    when (inst) {
        is CompiledBlock.SetTexture -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "set_texture")
            val sprite = inst.spriteExpr.evalString(vars, evalScope)
            checkSpriteOrReport(sprite, "set_texture")
            val alpha = inst.alphaExpr.evalFloat(vars, evalScope, 1f).coerceIn(0f, 1f)
            val sx = inst.scaleXExpr.evalFloat(vars, evalScope, 1f)
            val sy = inst.scaleYExpr.evalFloat(vars, evalScope, 1f)
            val cx = inst.cropXExpr.evalFloat(vars, evalScope, 0f).toInt()
            val cy = inst.cropYExpr.evalFloat(vars, evalScope, 0f).toInt()
            val cw = inst.cropWExpr.evalFloat(vars, evalScope, 0f).toInt()
            val ch = inst.cropHExpr.evalFloat(vars, evalScope, 0f).toInt()

            targets.forEach { (n, obj) ->
                objects[n] = obj.copy(
                    spriteName = sprite.ifBlank { null },
                    spriteAlpha = alpha, spriteScaleX = sx, spriteScaleY = sy,
                    spriteCropX = cx, spriteCropY = cy, spriteCropW = cw, spriteCropH = ch,
                    animPlaying = false, animCols = 1, animRows = 1, animCurrentFrame = 0, animElapsed = 0f
                )
                modifiedFields.getOrPut(n) { mutableSetOf() }.addAll(setOf("sprite", "spriteAlpha", "spriteScaleX", "spriteScaleY", "spriteCrop", "anim"))
            }
            onUpdate?.invoke()
        }

        // ── Покадровая анимация ───────────────────────────────────
        is CompiledBlock.AnimPlay -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "anim_play")
            val sprite = inst.spriteExpr.evalString(vars, evalScope)
            checkSpriteOrReport(sprite, "anim_play")
            val cols = inst.colsExpr.evalFloat(vars, evalScope, 4f).toInt().coerceAtLeast(1)
            val rows = inst.rowsExpr.evalFloat(vars, evalScope, 1f).toInt().coerceAtLeast(1)
            val start = inst.startFrameExpr.evalFloat(vars, evalScope, 0f).toInt().coerceAtLeast(0)
            val end = inst.endFrameExpr.evalFloat(vars, evalScope, 0f).toInt().coerceAtLeast(0)
            val fps = inst.fpsExpr.evalFloat(vars, evalScope, 12f).coerceAtLeast(0.1f)
            val loop = inst.loopExpr.evalString(vars, evalScope) != "false"
            val offX = inst.offsetXExpr.evalFloat(vars, evalScope, 0f).toInt().coerceAtLeast(0)
            val offY = inst.offsetYExpr.evalFloat(vars, evalScope, 0f).toInt().coerceAtLeast(0)
            val spX = inst.spacingXExpr.evalFloat(vars, evalScope, 0f).toInt().coerceAtLeast(0)
            val spY = inst.spacingYExpr.evalFloat(vars, evalScope, 0f).toInt().coerceAtLeast(0)
            val fw = inst.frameWExpr.evalFloat(vars, evalScope, 0f).toInt().coerceAtLeast(0)
            val fh = inst.frameHExpr.evalFloat(vars, evalScope, 0f).toInt().coerceAtLeast(0)

            targets.forEach { (n, obj) ->
                val chosenSprite = sprite.ifBlank { obj.spriteName }
                objects[n] = obj.copy(
                    spriteName = chosenSprite,
                    animCols = cols,
                    animRows = rows,
                    animStartFrame = start,
                    animEndFrame = end,
                    animFps = fps,
                    animLoop = loop,
                    animPlaying = true,
                    animCurrentFrame = start,
                    animElapsed = 0f,
                    animOffsetX = offX,
                    animOffsetY = offY,
                    animSpacingX = spX,
                    animSpacingY = spY,
                    animFrameWidth = fw,
                    animFrameHeight = fh
                )
                modifiedFields.getOrPut(n) { mutableSetOf() }.addAll(setOf("anim", "sprite"))
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.AnimStop -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "anim_stop")
            targets.forEach { (n, obj) ->
                objects[n] = obj.copy(animPlaying = false)
                modifiedFields.getOrPut(n) { mutableSetOf() }.add("anim")
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.AnimSetFrame -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "anim_set_frame")
            val frame = inst.frameExpr.evalFloat(vars, evalScope, 0f).toInt().coerceAtLeast(0)
            targets.forEach { (n, obj) ->
                objects[n] = obj.copy(animCurrentFrame = frame, animElapsed = 0f)
                modifiedFields.getOrPut(n) { mutableSetOf() }.add("anim")
            }
            onUpdate?.invoke()
        }

        // ── Частицы ───────────────────────────────────────────────
        is CompiledBlock.ParticleBurst -> {
            val bx = inst.xExpr.evalFloat(vars, evalScope, 0f)
            val by = inst.yExpr.evalFloat(vars, evalScope, 0f)
            val count = inst.countExpr.evalFloat(vars, evalScope, 20f).toInt().coerceIn(1, ParticleSystem.MAX_PARTICLES)
            val cStart = parseColor(inst.colorStartExpr.evalString(vars, evalScope).ifBlank { "#FFAA00" })
            val cEnd = parseColor(inst.colorEndExpr.evalString(vars, evalScope).ifBlank { "#FF0000" })
            val spd = inst.speedExpr.evalFloat(vars, evalScope, 150f)
            val sStart = inst.sizeStartExpr.evalFloat(vars, evalScope, 12f)
            val sEnd = inst.sizeEndExpr.evalFloat(vars, evalScope, 2f)
            val life = inst.lifetimeExpr.evalFloat(vars, evalScope, 0.8f)
            val grav = inst.gravityExpr.evalFloat(vars, evalScope, -100f)

            val spawned = ParticleSystem.burst(bx, by, count, cStart, cEnd, spd, sStart, sEnd, life, grav)
            particles.addAll(spawned)
            if (particles.size > ParticleSystem.MAX_PARTICLES) {
                val excess = particles.size - ParticleSystem.MAX_PARTICLES
                particles.subList(0, excess).clear()
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.ParticleEmitterCreate -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val ex = inst.xExpr.evalFloat(vars, evalScope, 0f)
            val ey = inst.yExpr.evalFloat(vars, evalScope, 0f)
            val rate = inst.rateExpr.evalFloat(vars, evalScope, 15f).coerceAtLeast(0.1f)
            val count = inst.countExpr.evalFloat(vars, evalScope, 2f).toInt().coerceIn(1, ParticleSystem.MAX_PARTICLES)
            val spd = inst.speedExpr.evalFloat(vars, evalScope, 60f)
            val sStart = inst.sizeStartExpr.evalFloat(vars, evalScope, 10f)
            val sEnd = inst.sizeEndExpr.evalFloat(vars, evalScope, 2f)
            val cStart = parseColor(inst.colorStartExpr.evalString(vars, evalScope).ifBlank { "#FFAA00" })
            val cEnd = parseColor(inst.colorEndExpr.evalString(vars, evalScope).ifBlank { "#FF0000" })
            val life = inst.lifetimeExpr.evalFloat(vars, evalScope, 0.6f)
            val grav = inst.gravityExpr.evalFloat(vars, evalScope, 50f)

            particleEmitters[inst.name] = ParticleEmitterState(
                name = inst.name,
                targetName = target,
                x = ex, y = ey,
                rate = rate,
                countPerEmission = count,
                speed = spd,
                sizeStart = sStart, sizeEnd = sEnd,
                colorStart = cStart, colorEnd = cEnd,
                lifetime = life, gravity = grav,
                enabled = true, timer = 0f
            )
        }

        is CompiledBlock.ParticleEmitterStop -> {
            if (inst.name == "all" || inst.name.isBlank()) {
                particleEmitters.clear()
            } else {
                particleEmitters.remove(inst.name)
            }
        }

        // ── Визуальные эффекты ────────────────────────────────────
        is CompiledBlock.ScreenShake -> {
            val intensity = inst.intensityExpr.evalFloat(vars, evalScope, 15f)
            val duration = inst.durationExpr.evalFloat(vars, evalScope, 0.3f)
            screenShakeRef[0] = ScreenShakeState(intensity = intensity, duration = duration, elapsed = 0f)
            onUpdate?.invoke()
        }

        is CompiledBlock.ScreenFlash -> {
            val colStr = inst.colorExpr.evalString(vars, evalScope)
            val col = parseColor(colStr.ifBlank { "#FFFFFF" })
            val duration = inst.durationExpr.evalFloat(vars, evalScope, 0.2f)
            screenFlashRef[0] = ScreenFlashState(color = col, duration = duration, elapsed = 0f, active = true)
            onUpdate?.invoke()
        }

        is CompiledBlock.CameraBounds -> {
            val minX = inst.minXExpr.evalFloat(vars, evalScope, -1000f)
            val maxX = inst.maxXExpr.evalFloat(vars, evalScope, 1000f)
            val minY = inst.minYExpr.evalFloat(vars, evalScope, -1000f)
            val maxY = inst.maxYExpr.evalFloat(vars, evalScope, 1000f)
            val existing = cameraRef[0] ?: SimCamera(name = "cam1", enabled = true)
            cameraRef[0] = existing.copy(
                boundMinX = minX, boundMaxX = maxX, boundMinY = minY, boundMaxY = maxY
            )
            cameraModifiedRef[0] = true
            onUpdate?.invoke()
        }

        is CompiledBlock.CameraZoom -> {
            val name = inst.nameExpr.evalString(vars, evalScope)
            val targetZ = inst.zoomExpr.evalFloat(vars, evalScope, 1f).coerceIn(0.05f, 20f)
            val sm = inst.smoothingExpr.evalFloat(vars, evalScope, 1f).coerceIn(0.01f, 1f)
            val existing = cameraRef[0] ?: SimCamera(name = name.ifBlank { "cam1" }, enabled = true)
            if (name.isBlank() || name.equals("all", ignoreCase = true) || existing.name.isBlank() || existing.name.equals(name, ignoreCase = true)) {
                cameraRef[0] = existing.copy(
                    targetZoom = targetZ,
                    zoomSmoothing = sm,
                    zoom = if (sm >= 0.99f) targetZ else existing.zoom
                )
                cameraModifiedRef[0] = true
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimCameraBlock -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val smoothing = inst.smoothingExpr.evalFloat(vars, evalScope, 0.1f).coerceIn(0.01f, 1f)
            val rawUiTags = inst.uiTagsExpr.evalString(vars, evalScope)
            val uiTags = rawUiTags.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }.toSet()
            val existing = cameraRef[0]
            cameraRef[0] = (existing ?: SimCamera(name = inst.name)).copy(
                name = inst.name,
                enabled = inst.enabled,
                targetName = target,
                smoothing = smoothing,
                uiTags = uiTags
            )
            cameraModifiedRef[0] = true
            onUpdate?.invoke()
        }

        is CompiledBlock.CameraToggle -> {
            val en = inst.enabledExpr.evalString(vars, evalScope) == "true"
            cameraRef[0]?.let {
                if (it.name == inst.name) {
                    cameraRef[0] = it.copy(enabled = en)
                    cameraModifiedRef[0] = true
                }
            }
            onUpdate?.invoke()
        }
        else -> return false
    }
    return true
}
