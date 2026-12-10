package su.SkrinVex.SkriCode.engine

import androidx.compose.ui.graphics.Color
import su.SkrinVex.SkriCode.engine.compiler.CompiledBlock
import su.SkrinVex.SkriCode.engine.SimEngine.parseColor

/** Объекты сцены: создание, перемещение, вид, текст, слои, джойстики, теги. Возвращает false, если инструкция не из этой группы. */
internal suspend fun ExecContext.execObjectOp(inst: CompiledBlock): Boolean {
    when (inst) {
        is CompiledBlock.SetTag -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val rawTags = inst.tagExpr.evalString(vars, evalScope)
            val tagsToAdd = rawTags.split(",").map { it.trim().trimStart('#').trim() }.filter { it.isNotBlank() }.toSet()
            val targets = getObjectsOrReport(target, "set_tag")
            targets.forEach { (name, obj) ->
                val newTags = if (tagsToAdd.isNotEmpty()) obj.tags + tagsToAdd else obj.tags
                objects[name] = obj.copy(tags = newTags)
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("tags")
                log += "  Тег ${tagsToAdd.joinToString(", ") { "#$it" }} установлен для «$name»"
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimCreate -> {
            val name = inst.nameExpr.evalString(vars, evalScope).trim()
            if (name.isNotBlank()) {
                val existing = objects[name]
                val x = inst.xExpr.evalFloat(vars, evalScope, 0f)
                val y = inst.yExpr.evalFloat(vars, evalScope, 0f)
                val w = inst.widthExpr.evalFloat(vars, evalScope, 100f).coerceAtLeast(1f)
                val h = inst.heightExpr.evalFloat(vars, evalScope, 60f).coerceAtLeast(1f)
                val r = inst.radiusExpr.evalFloat(vars, evalScope, 8f).coerceAtLeast(0f)
                val cStr = inst.colorExpr.evalString(vars, evalScope)
                val col = parseColor(cStr.ifBlank { "#4F8EF7" })

                objects[name] = SimObject(
                    name = name, x = x, y = y, width = w, height = h, radius = r, color = col,
                    tags = if (inst.tags.isNotEmpty()) inst.tags else (existing?.tags ?: emptySet()),
                    zOrder = inst.zOrder,
                    tapScriptId = existing?.tapScriptId,
                    holdScriptId = existing?.holdScriptId,
                    collisionScriptId = existing?.collisionScriptId,
                    collisionEndScriptId = existing?.collisionEndScriptId,
                    physicsBody = existing?.physicsBody,
                    hitbox = existing?.hitbox ?: Hitbox()
                )
                deletedObjects.remove(name)
                modifiedFields.getOrPut(name) { mutableSetOf() }.addAll(setOf("x", "y", "width", "height", "color", "radius", "tags", "hitbox"))
                log += "  Объект «$name» ($x, $y) ${w.toInt()}x${h.toInt()}"
                onUpdate?.invoke()
            } else {
                recordError("Блок sim_create: не указано имя создаваемого объекта")
            }
        }

        is CompiledBlock.SimText -> {
            val name = inst.nameExpr.evalString(vars, evalScope).trim()
            if (name.isNotBlank()) {
                val existing = objects[name]
                val text = inst.textExpr.evalString(vars, evalScope)
                val x = inst.xExpr.evalFloat(vars, evalScope, 0f)
                val y = inst.yExpr.evalFloat(vars, evalScope, 0f)
                val w = inst.widthExpr.evalFloat(vars, evalScope, 200f).coerceAtLeast(1f)
                val h = inst.heightExpr.evalFloat(vars, evalScope, 40f).coerceAtLeast(1f)
                val size = inst.sizeExpr.evalFloat(vars, evalScope, 16f).coerceAtLeast(6f)
                val col = parseColor(inst.textColorExpr.evalString(vars, evalScope).ifBlank { "#FFFFFF" })

                objects[name] = SimObject(
                    name = name, x = x, y = y, width = w, height = h, radius = 0f,
                    color = Color.Transparent, textColor = col, label = text, fontSize = size, bold = inst.bold,
                    tags = if (inst.tags.isNotEmpty()) inst.tags else (existing?.tags ?: emptySet()),
                    zOrder = inst.zOrder,
                    tapScriptId = existing?.tapScriptId,
                    holdScriptId = existing?.holdScriptId,
                    collisionScriptId = existing?.collisionScriptId,
                    collisionEndScriptId = existing?.collisionEndScriptId,
                    physicsBody = existing?.physicsBody,
                    hitbox = existing?.hitbox ?: Hitbox()
                )
                deletedObjects.remove(name)
                modifiedFields.getOrPut(name) { mutableSetOf() }.addAll(setOf("x", "y", "width", "height", "label", "fontSize", "bold", "color", "textColor", "hitbox"))
                log += "  Текст «$name»: \"$text\""
                onUpdate?.invoke()
            } else {
                recordError("Блок sim_text: не указано имя текстового объекта")
            }
        }

        is CompiledBlock.SimSprite -> {
            val name = inst.nameExpr.evalString(vars, evalScope).trim()
            if (name.isNotBlank()) {
                val existing = objects[name]
                val sprite = inst.spriteExpr.evalString(vars, evalScope)
                checkSpriteOrReport(sprite, "sim_sprite")
                val alpha = inst.alphaExpr.evalFloat(vars, evalScope, 1f).coerceIn(0f, 1f)
                val spriteAsset = ExprEval.sprites.find { it.name == sprite }
                val rawW = inst.widthExpr.evalFloat(vars, evalScope, 0f)
                val rawH = inst.heightExpr.evalFloat(vars, evalScope, 0f)
                val w = if (rawW > 0f) rawW else (spriteAsset?.width?.toFloat() ?: 100f)
                val h = if (rawH > 0f) rawH else (spriteAsset?.height?.toFloat() ?: 100f)
                val x = inst.xExpr.evalFloat(vars, evalScope, 0f)
                val y = inst.yExpr.evalFloat(vars, evalScope, 0f)

                objects[name] = SimObject(
                    name = name, x = x, y = y, width = w.coerceAtLeast(1f), height = h.coerceAtLeast(1f),
                    radius = 0f, color = Color.Transparent, spriteName = sprite.ifBlank { null },
                    spriteAlpha = alpha,
                    tags = if (inst.tags.isNotEmpty()) inst.tags else (existing?.tags ?: emptySet()),
                    zOrder = inst.zOrder,
                    tapScriptId = existing?.tapScriptId,
                    holdScriptId = existing?.holdScriptId,
                    collisionScriptId = existing?.collisionScriptId,
                    collisionEndScriptId = existing?.collisionEndScriptId,
                    physicsBody = existing?.physicsBody,
                    hitbox = existing?.hitbox ?: Hitbox()
                )
                deletedObjects.remove(name)
                modifiedFields.getOrPut(name) { mutableSetOf() }.addAll(setOf("x", "y", "width", "height", "sprite", "spriteAlpha", "hitbox"))
                log += "  Спрайт «$name» ($x, $y) ${w.toInt()}x${h.toInt()}"
                onUpdate?.invoke()
            } else {
                recordError("Блок sim_sprite: не указано имя спрайт-объекта")
            }
        }

        is CompiledBlock.SimButton -> {
            val name = inst.nameExpr.evalString(vars, evalScope).trim()
            if (name.isNotBlank()) {
                val existing = objects[name]
                val text = inst.textExpr.evalString(vars, evalScope)
                val x = inst.xExpr.evalFloat(vars, evalScope, 0f)
                val y = inst.yExpr.evalFloat(vars, evalScope, 0f)
                val w = inst.widthExpr.evalFloat(vars, evalScope, 160f).coerceAtLeast(1f)
                val h = inst.heightExpr.evalFloat(vars, evalScope, 50f).coerceAtLeast(1f)
                val rad = inst.radiusExpr.evalFloat(vars, evalScope, 8f).coerceAtLeast(0f)
                val size = inst.sizeExpr.evalFloat(vars, evalScope, 16f).coerceAtLeast(6f)
                val col = parseColor(inst.colorExpr.evalString(vars, evalScope).ifBlank { "#4F8EF7" })
                val textCol = parseColor(inst.textColorExpr.evalString(vars, evalScope).ifBlank { "#FFFFFF" })

                objects[name] = SimObject(
                    name = name, x = x, y = y, width = w, height = h, radius = rad,
                    color = col, textColor = textCol, label = text, fontSize = size, bold = inst.bold,
                    tags = if (inst.tags.isNotEmpty()) inst.tags else (existing?.tags ?: emptySet()),
                    zOrder = inst.zOrder,
                    tapScriptId = existing?.tapScriptId,
                    holdScriptId = existing?.holdScriptId,
                    collisionScriptId = existing?.collisionScriptId,
                    collisionEndScriptId = existing?.collisionEndScriptId,
                    physicsBody = existing?.physicsBody,
                    hitbox = existing?.hitbox ?: Hitbox()
                )
                deletedObjects.remove(name)
                modifiedFields.getOrPut(name) { mutableSetOf() }.addAll(setOf("x", "y", "width", "height", "radius", "label", "fontSize", "bold", "color", "textColor", "hitbox"))
                log += "  Кнопка «$name»: \"$text\" ($x, $y)"
                onUpdate?.invoke()
            } else {
                recordError("Блок sim_button: не указано имя кнопки")
            }
        }

        is CompiledBlock.SimTextInput -> {
            val name = inst.nameExpr.evalString(vars, evalScope).trim()
            if (name.isNotBlank()) {
                val existing = objects[name]
                val placeholder = inst.placeholderExpr.evalString(vars, evalScope)
                val text = inst.initialTextExpr.evalString(vars, evalScope)
                val x = inst.xExpr.evalFloat(vars, evalScope, 0f)
                val y = inst.yExpr.evalFloat(vars, evalScope, 0f)
                val defH = if (inst.multiline) 90f else 52f
                val w = inst.widthExpr.evalFloat(vars, evalScope, 260f).coerceAtLeast(1f)
                val h = inst.heightExpr.evalFloat(vars, evalScope, defH).coerceAtLeast(1f)
                val rad = inst.radiusExpr.evalFloat(vars, evalScope, 8f).coerceAtLeast(0f)
                val size = inst.sizeExpr.evalFloat(vars, evalScope, 15f).coerceAtLeast(6f)
                val col = parseColor(inst.colorExpr.evalString(vars, evalScope).ifBlank { "#1E293B" })
                val textCol = parseColor(inst.textColorExpr.evalString(vars, evalScope).ifBlank { "#FFFFFF" })
                val btnTarget = inst.buttonTargetExpr.evalString(vars, evalScope).trim()
                val trigger = if (inst.multiline) "button" else inst.trigger

                if (inst.targetVar.isBlank()) {
                    recordError("Блок sim_text_input «$name»: не указана переменная для сохранения значения")
                }
                if (trigger == "button" && btnTarget.isBlank()) {
                    recordError("Блок sim_text_input «$name»: выбран триггер по клику, но не указан объект-кнопка")
                }
                if (inst.targetVar.isNotBlank() && inst.targetVar !in vars) {
                    vars[inst.targetVar] = text
                }

                objects[name] = SimObject(
                    name = name, x = x, y = y, width = w, height = h, radius = rad,
                    color = col, textColor = textCol, label = text, fontSize = size, bold = false,
                    isTextInput = true, multiline = inst.multiline, placeholder = placeholder, targetVar = inst.targetVar,
                    inputTrigger = trigger, inputButton = btnTarget,
                    tags = inst.tags, zOrder = inst.zOrder,
                    tapScriptId = existing?.tapScriptId,
                    holdScriptId = existing?.holdScriptId,
                    collisionScriptId = existing?.collisionScriptId,
                    collisionEndScriptId = existing?.collisionEndScriptId,
                    physicsBody = existing?.physicsBody,
                    hitbox = existing?.hitbox ?: Hitbox()
                )
                deletedObjects.remove(name)
                modifiedFields.getOrPut(name) { mutableSetOf() }.addAll(setOf("x", "y", "width", "height", "radius", "label", "fontSize", "color", "textColor", "isTextInput", "multiline", "placeholder", "targetVar", "inputTrigger", "inputButton", "hitbox"))
                log += "  Поле ввода «$name» [переменная: {${inst.targetVar.ifBlank { "не указана" }}}]: \"$text\""
                onUpdate?.invoke()
            } else {
                recordError("Блок sim_text_input: не указано имя поля ввода")
            }
        }

        is CompiledBlock.SimClearFocus -> {
            clearFocusRef[0]++
            log += "  Снят фокус с поля ввода"
            onUpdate?.invoke()
        }

        is CompiledBlock.SimMove -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_move")
            val mode = inst.mode
            val dx = inst.xExpr.evalFloat(vars, evalScope, 0f)
            val dy = inst.yExpr.evalFloat(vars, evalScope, 0f)

            targets.forEach { (name, obj) ->
                val nx = if (mode == "step") obj.x + dx else dx
                val ny = if (mode == "step") obj.y + dy else dy
                objects[name] = obj.copy(x = nx, y = ny)
                val mSet = modifiedFields.getOrPut(name) { mutableSetOf() }
                mSet.add("x")
                mSet.add("y")
            }
            log += "  «$target» move ($mode: $dx, $dy)"
            onUpdate?.invoke()
        }

        is CompiledBlock.SimResize -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_resize")
            val w = inst.widthExpr.evalFloat(vars, evalScope, 100f).coerceAtLeast(1f)
            val h = inst.heightExpr.evalFloat(vars, evalScope, 60f).coerceAtLeast(1f)
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(width = w, height = h)
                modifiedFields.getOrPut(name) { mutableSetOf() }.addAll(setOf("width", "height"))
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimColor -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_color")
            val col = parseColor(inst.colorExpr.evalString(vars, evalScope))
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(color = col)
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("color")
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimUpdateText -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_update_text")
            val text = inst.textExpr.evalString(vars, evalScope)
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(label = text)
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("label")
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimRotate -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_rotate")
            val angle = inst.angleExpr.evalFloat(vars, evalScope, 0f)
            targets.forEach { (name, obj) ->
                val nr = if (inst.mode == "step") obj.rotation + angle else angle
                objects[name] = obj.copy(rotation = nr % 360f)
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("rotation")
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimHide -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_hide")
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(visible = false)
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("visible")
            }
            joysticks[target]?.let { joysticks[target] = it.copy(visible = false) }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimShow -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_show")
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(visible = true)
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("visible")
            }
            joysticks[target]?.let { joysticks[target] = it.copy(visible = true) }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimAlpha -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_alpha")
            val rawAlpha = inst.alphaExpr.evalFloat(vars, evalScope, 1f)
            val alphaVal = if (rawAlpha > 1.0f && rawAlpha <= 100f) (rawAlpha / 100f).coerceIn(0f, 1f) else rawAlpha.coerceIn(0f, 1f)
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(alpha = alphaVal, spriteAlpha = alphaVal)
                val mSet = modifiedFields.getOrPut(name) { mutableSetOf() }
                mSet.add("alpha")
                mSet.add("spriteAlpha")
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimTouchDisable -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_touch_disable")
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(touchEnabled = false)
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("touchEnabled")
                log += "  Касания запрещены для «$name»"
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimTouchEnable -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_touch_enable")
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(touchEnabled = true)
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("touchEnabled")
                log += "  Касания разрешены для «$name»"
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimDelete -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_delete")
            targets.forEach { (name, _) -> objects.remove(name); deletedObjects += name }
            if (joysticks.containsKey(target)) { joysticks.remove(target); deletedJoysticks += target }
        }

        is CompiledBlock.SimModify -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_modify")
            targets.forEach { (name, obj) ->
                var modified = obj
                val mSet = modifiedFields.getOrPut(name) { mutableSetOf() }
                for ((propName, propExpr) in inst.props) {
                    mSet.add(propName)
                    val resolved = propExpr.evalString(vars, evalScope)
                    modified = when (propName) {
                        "x" -> modified.copy(x = propExpr.evalFloat(vars, evalScope, modified.x))
                        "y" -> modified.copy(y = propExpr.evalFloat(vars, evalScope, modified.y))
                        "width" -> modified.copy(width = propExpr.evalFloat(vars, evalScope, modified.width).coerceAtLeast(1f))
                        "height" -> modified.copy(height = propExpr.evalFloat(vars, evalScope, modified.height).coerceAtLeast(1f))
                        "radius" -> modified.copy(radius = propExpr.evalFloat(vars, evalScope, modified.radius).coerceAtLeast(0f))
                        "color" -> modified.copy(color = parseColor(resolved))
                        "visible" -> modified.copy(visible = resolved == "true")
                        "touchEnabled", "touch_enabled", "touchable" -> modified.copy(touchEnabled = resolved == "true")
                        "rotation" -> modified.copy(rotation = propExpr.evalFloat(vars, evalScope, modified.rotation) % 360f)
                        "label" -> modified.copy(label = resolved)
                        "fontSize" -> modified.copy(fontSize = propExpr.evalFloat(vars, evalScope, modified.fontSize).coerceAtLeast(6f))
                        "bold" -> modified.copy(bold = resolved == "true")
                        "textColor" -> modified.copy(textColor = if (resolved.isNotBlank()) parseColor(resolved) else null)
                        "sprite" -> modified.copy(spriteName = resolved.ifBlank { null })
                        "spriteAlpha" -> modified.copy(spriteAlpha = propExpr.evalFloat(vars, evalScope, 1f).coerceIn(0f, 1f))
                        "alpha", "opacity" -> {
                            val a = propExpr.evalFloat(vars, evalScope, 1f)
                            val aVal = if (a > 1f && a <= 100f) (a / 100f).coerceIn(0f, 1f) else a.coerceIn(0f, 1f)
                            modified.copy(alpha = aVal, spriteAlpha = aVal)
                        }
                        "spriteScaleX" -> modified.copy(spriteScaleX = propExpr.evalFloat(vars, evalScope, 1f))
                        "spriteScaleY" -> modified.copy(spriteScaleY = propExpr.evalFloat(vars, evalScope, 1f))
                        "physics_enabled" -> {
                            val body = modified.physicsBody ?: PhysicsBody()
                            modified.copy(physicsBody = body.copy(enabled = resolved == "true"))
                        }
                        "physics_static" -> {
                            val body = modified.physicsBody ?: PhysicsBody()
                            modified.copy(physicsBody = body.copy(isStatic = resolved == "true"))
                        }
                        "physics_gravity" -> {
                            val body = modified.physicsBody ?: PhysicsBody()
                            modified.copy(physicsBody = body.copy(gravity = propExpr.evalFloat(vars, evalScope, -9.8f)))
                        }
                        "physics_bounciness" -> {
                            val body = modified.physicsBody ?: PhysicsBody()
                            modified.copy(physicsBody = body.copy(bounciness = propExpr.evalFloat(vars, evalScope, 0f).coerceIn(0f, 1f)))
                        }
                        "physics_mass" -> {
                            val body = modified.physicsBody ?: PhysicsBody()
                            modified.copy(physicsBody = body.copy(mass = propExpr.evalFloat(vars, evalScope, 1f).coerceAtLeast(0.01f)))
                        }
                        "physics_vx" -> {
                            val body = modified.physicsBody ?: PhysicsBody()
                            modified.copy(physicsBody = body.copy(velocityX = propExpr.evalFloat(vars, evalScope, 0f)))
                        }
                        "physics_vy" -> {
                            val body = modified.physicsBody ?: PhysicsBody()
                            modified.copy(physicsBody = body.copy(velocityY = propExpr.evalFloat(vars, evalScope, 0f)))
                        }
                        "tag", "tags" -> {
                            val newTags = resolved.split(",").map { it.trim().trimStart('#').trim() }.filter { it.isNotBlank() }.toSet()
                            if (newTags.isNotEmpty()) modified.copy(tags = modified.tags + newTags) else modified
                        }
                        else -> modified
                    }
                }
                objects[name] = modified
            }
        }

        is CompiledBlock.SimBgColor -> {
            val colStr = inst.colorExpr.evalString(vars, evalScope)
            val col = parseColor(colStr.ifBlank { "#0F172A" })
            backgroundColorRef[0] = col
            onUpdate?.invoke()
        }

        is CompiledBlock.SimLayer -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_layer")
            val layer = inst.layerExpr.evalFloat(vars, evalScope, 0f).toInt()
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(zOrder = layer)
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("zOrder")
            }
        }

        is CompiledBlock.SimJoystick -> {
            joysticks[inst.name] = JoystickState(
                name = inst.name,
                x = inst.xExpr.evalFloat(vars, evalScope, 0f),
                y = inst.yExpr.evalFloat(vars, evalScope, 0f),
                baseRadius = inst.baseRadius,
                knobRadius = inst.knobRadius,
                baseColor = inst.baseColor,
                knobColor = inst.knobColor,
                targetObject = inst.target,
                speed = inst.speed,
                directional = inst.directional
            )
        }
        else -> return false
    }
    return true
}
