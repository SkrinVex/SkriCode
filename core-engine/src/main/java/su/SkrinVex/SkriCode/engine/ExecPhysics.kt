package su.SkrinVex.SkriCode.engine

import su.SkrinVex.SkriCode.engine.compiler.CompiledBlock
import su.SkrinVex.SkriCode.engine.SimEngine.parseHitboxPoints

/** Физика: тела, импульсы, хитбоксы, игнорирование столкновений. Возвращает false, если инструкция не из этой группы. */
internal suspend fun ExecContext.execPhysicsOp(inst: CompiledBlock): Boolean {
    when (inst) {
        is CompiledBlock.SimPhysics -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_physics")
            val g = inst.gravityExpr.evalFloat(vars, evalScope, -9.8f)
            val bounce = inst.bouncinessExpr.evalFloat(vars, evalScope, 0f).coerceIn(0f, 1f)
            val m = inst.massExpr.evalFloat(vars, evalScope, 1f).coerceAtLeast(0.01f)
            val vx = inst.vxExpr.evalFloat(vars, evalScope, 0f)
            val vy = inst.vyExpr.evalFloat(vars, evalScope, 0f)
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(physicsBody = PhysicsBody(
                    enabled = true, gravity = g, isStatic = inst.isStatic,
                    bounciness = bounce, mass = m, velocityX = vx, velocityY = vy
                ))
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("physicsBody")
            }
        }

        is CompiledBlock.PhysicsImpulse -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "physics_impulse")
            val dvx = inst.vxExpr.evalFloat(vars, evalScope, 0f)
            val dvy = inst.vyExpr.evalFloat(vars, evalScope, 0f)
            targets.forEach { (name, obj) ->
                val body = obj.physicsBody ?: return@forEach
                if (body.isStatic) return@forEach
                objects[name] = obj.copy(physicsBody = body.copy(
                    velocityX = body.velocityX + dvx,
                    velocityY = body.velocityY + dvy
                ))
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("physicsBody")
            }
        }

        is CompiledBlock.PhysicsMove -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "physics_move")
            val speed = inst.speedExpr.evalFloat(vars, evalScope, 0f)
            val turn = inst.turnExpr.evalFloat(vars, evalScope, 0f)
            val friction = inst.frictionExpr.evalFloat(vars, evalScope, 0.9f).coerceIn(0f, 1f)
            targets.forEach { (name, obj) ->
                val body = obj.physicsBody ?: return@forEach
                if (body.isStatic) return@forEach
                val newRot = (obj.rotation + turn) % 360f
                val rad = Math.toRadians(newRot.toDouble())
                val dirX = kotlin.math.sin(rad).toFloat()
                val dirY = kotlin.math.cos(rad).toFloat()
                val newVx = (body.velocityX + dirX * speed) * friction
                val newVy = (body.velocityY + dirY * speed) * friction
                objects[name] = obj.copy(
                    rotation = newRot,
                    physicsBody = body.copy(velocityX = newVx, velocityY = newVy)
                )
                modifiedFields.getOrPut(name) { mutableSetOf() }.addAll(setOf("rotation", "physicsBody"))
            }
        }

        is CompiledBlock.SimHitbox -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_hitbox")
            val ptsStr = inst.pointsExpr.evalString(vars, evalScope)
            val pts = parseHitboxPoints(ptsStr)
            val hbType = if (inst.type.equals("manual", ignoreCase = true) || pts.isNotEmpty()) HitboxType.MANUAL else HitboxType.AUTO
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(hitbox = Hitbox(type = hbType, points = pts))
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("hitbox")
            }
        }

        is CompiledBlock.SimNoCollision -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_no_collision")
            val ignore = inst.ignoreExpr.evalString(vars, evalScope).split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
            targets.forEach { (name, obj) ->
                objects[name] = obj.copy(collisionIgnore = obj.collisionIgnore + ignore)
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("collisionIgnore")
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.SimRestoreCollision -> {
            val target = inst.targetExpr.evalString(vars, evalScope)
            val targets = getObjectsOrReport(target, "sim_restore_collision")
            val rawUnignore = inst.targetUnignoreExpr.evalString(vars, evalScope).trim()
            val toRestore = rawUnignore.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
            val isAll = toRestore.isEmpty() || toRestore.any { it.equals("all", ignoreCase = true) || it == "*" }
            targets.forEach { (name, obj) ->
                val newIgnore = if (isAll) {
                    emptySet()
                } else {
                    obj.collisionIgnore.filterNot { ignored ->
                        toRestore.any { r ->
                            ignored.equals(r, ignoreCase = true) ||
                            (r.startsWith("#") && ignored.removePrefix("#").equals(r.removePrefix("#"), ignoreCase = true)) ||
                            (ignored.startsWith("#") && ignored.removePrefix("#").equals(r.removePrefix("#"), ignoreCase = true))
                        }
                    }.toSet()
                }
                objects[name] = obj.copy(collisionIgnore = newIgnore)
                modifiedFields.getOrPut(name) { mutableSetOf() }.add("collisionIgnore")
            }
            onUpdate?.invoke()
        }

        is CompiledBlock.PhysicsToggle -> {
            val en = inst.enabledExpr.evalString(vars, evalScope) == "true"
            setPhysicsEnabled(en)
        }
        else -> return false
    }
    return true
}
