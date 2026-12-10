package su.SkrinVex.SkriCode.engine

import android.content.Context
import kotlinx.serialization.builtins.serializer
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import su.SkrinVex.SkriCode.block.BlockDef
import su.SkrinVex.SkriCode.data.ProjectTable
import su.SkrinVex.SkriCode.data.ProjectVar
import su.SkrinVex.SkriCode.data.Script
import su.SkrinVex.SkriCode.data.ScriptEvent
import su.SkrinVex.SkriCode.data.SpriteAsset
import su.SkrinVex.SkriCode.data.deserialize
import su.SkrinVex.SkriCode.engine.ast.ExprCompiler
import su.SkrinVex.SkriCode.engine.compiler.BlockCompiler
import su.SkrinVex.SkriCode.engine.compiler.CompiledBlock

object SimEngine {

    /** Формат сохранённой таблицы — плоский JSON-объект строка→строка (совместим с прежним Gson). */
    internal val TABLE_SERIALIZER = kotlinx.serialization.builtins.MapSerializer(
        String.serializer(), String.serializer()
    )

    /** SharedPreferences для блоков «Сохранить/Загрузить». Историческое имя — не менять, там данные игроков. */
    const val SAVES_PREFS = "skripts_saves"

    var appContext: Context? = null
    var projectName: String = ""
    var soundManager: SoundManager? = null

    suspend fun run(
        scripts: List<Script>,
        globalVarDefs: List<ProjectVar>,
        globalTableDefs: List<ProjectTable> = emptyList(),
        locationBlocks: List<su.SkrinVex.SkriCode.data.SerializedBlock> = emptyList(),
        sprites: List<SpriteAsset> = emptyList(),
        projectId: String = "",
        backgroundScope: kotlinx.coroutines.CoroutineScope? = null,
        getLatestState: (() -> SimState)? = null,
        onUpdate: (SimState) -> Unit = {}
    ): SimState {
        val objects = mutableMapOf<String, SimObject>()
        val joysticks = mutableMapOf<String, JoystickState>()
        val log = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val globalVars = globalVarDefs.associate { it.name to it.value }.toMutableMap()
        val globalTables = globalTableDefs.associate { it.name to it.entries.toMutableMap() }
            .mapValues { it.value.toMutableMap() }.toMutableMap()
        var physicsEnabled = true

        // Синхронизируем спрайты в ExprEval
        ExprEval.sprites = sprites

        // Создаём объекты локации до выполнения скриптов
        locationBlocks.mapNotNull { it.deserialize() }.forEach { block ->
            val name = block.params["name"]?.value?.trim() ?: return@forEach
            if (name.isBlank()) return@forEach
            fun p(key: String) = block.params[key]?.value ?: ""
            fun pf(key: String, def: Float) = p(key).toFloatOrNull() ?: def

            val rawTags = (p("_tags").ifBlank { p("tags") }).ifBlank { p("tag") }
            val tags = rawTags.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }.toSet()
            val zOrder = p("_zOrder").toIntOrNull() ?: 0
            val hasPhysics = p("_physics") == "true"
            val physicsBody = if (hasPhysics) PhysicsBody(
                enabled = true,
                gravity = pf("_gravity", -9.8f),
                isStatic = p("_static") == "true" || p("isStatic") == "true" || p("static") == "true",
                bounciness = pf("_bounciness", 0f).coerceIn(0f, 1f),
                mass = pf("_mass", 1f).coerceAtLeast(0.01f),
                velocityX = pf("_vx", 0f),
                velocityY = pf("_vy", 0f)
            ) else null
            val hitboxType = if (p("_hitbox_type") == "manual" || p("type") == "manual") HitboxType.MANUAL else HitboxType.AUTO
            val hitboxPts = if (hitboxType == HitboxType.MANUAL) parseHitboxPoints(p("_hitbox_points").ifBlank { p("points") }) else emptyList()
            val hitbox = Hitbox(type = if (hitboxPts.isNotEmpty()) HitboxType.MANUAL else hitboxType, points = hitboxPts)

            when (block.type) {
                "sim_create" -> objects[name] = SimObject(
                    name = name,
                    x = ExprCompiler.compile(p("x").ifBlank { "0" }).evalFloat(emptyMap(), ExprEval.fallbackScope),
                    y = ExprCompiler.compile(p("y").ifBlank { "0" }).evalFloat(emptyMap(), ExprEval.fallbackScope),
                    width = pf("width", 100f).coerceAtLeast(1f),
                    height = pf("height", 60f).coerceAtLeast(1f),
                    radius = pf("radius", 8f).coerceAtLeast(0f),
                    color = parseColor(p("color").ifBlank { "#4F8EF7" }),
                    tags = tags, physicsBody = physicsBody, hitbox = hitbox, zOrder = zOrder
                )
                "sim_text" -> objects[name] = SimObject(
                    name = name,
                    x = ExprCompiler.compile(p("x").ifBlank { "0" }).evalFloat(emptyMap(), ExprEval.fallbackScope),
                    y = ExprCompiler.compile(p("y").ifBlank { "0" }).evalFloat(emptyMap(), ExprEval.fallbackScope),
                    width = pf("width", 200f).coerceAtLeast(1f),
                    height = pf("height", 40f).coerceAtLeast(1f),
                    radius = 0f,
                    color = Color.Transparent,
                    textColor = parseColor(p("textColor").ifBlank { "#FFFFFF" }),
                    label = p("text"),
                    fontSize = pf("size", 16f),
                    bold = p("bold") == "true",
                    tags = tags, physicsBody = physicsBody, hitbox = hitbox, zOrder = zOrder
                )
                "sim_sprite" -> {
                    val spriteName = p("sprite")
                    val spriteAsset = sprites.find { it.name == spriteName }
                    if (spriteName.isNotBlank() && spriteAsset == null) {
                        val msg = "Спрайт «$spriteName» объекта «$name» не найден в проекте"
                        if (msg !in errors && errors.size < 50) errors += msg
                    }
                    val rawW = pf("width", 0f); val rawH = pf("height", 0f)
                    val w = if (rawW > 0f) rawW else (spriteAsset?.width?.toFloat() ?: 100f)
                    val h = if (rawH > 0f) rawH else (spriteAsset?.height?.toFloat() ?: 100f)
                    objects[name] = SimObject(
                        name = name,
                        x = ExprCompiler.compile(p("x").ifBlank { "0" }).evalFloat(emptyMap(), ExprEval.fallbackScope),
                        y = ExprCompiler.compile(p("y").ifBlank { "0" }).evalFloat(emptyMap(), ExprEval.fallbackScope),
                        width = w.coerceAtLeast(1f), height = h.coerceAtLeast(1f),
                        radius = 0f, color = Color.Transparent,
                        spriteName = spriteName.ifBlank { null },
                        spriteAlpha = pf("alpha", 1f).coerceIn(0f, 1f),
                        tags = tags, physicsBody = physicsBody, hitbox = hitbox, zOrder = zOrder
                    )
                }
                "sim_button" -> objects[name] = SimObject(
                    name = name,
                    x = ExprCompiler.compile(p("x").ifBlank { "0" }).evalFloat(emptyMap(), ExprEval.fallbackScope),
                    y = ExprCompiler.compile(p("y").ifBlank { "0" }).evalFloat(emptyMap(), ExprEval.fallbackScope),
                    width = pf("width", 160f).coerceAtLeast(1f),
                    height = pf("height", 50f).coerceAtLeast(1f),
                    radius = pf("radius", 8f).coerceAtLeast(0f),
                    color = parseColor(p("color").ifBlank { "#4F8EF7" }),
                    textColor = parseColor(p("textColor").ifBlank { "#FFFFFF" }),
                    label = p("text"),
                    fontSize = pf("size", 16f),
                    bold = p("bold") == "true",
                    tags = tags, physicsBody = physicsBody, hitbox = hitbox, zOrder = zOrder
                )
                "sim_text_input" -> {
                    val isMulti = p("multiline") == "true"
                    val defaultH = if (isMulti) 90f else 52f
                    val targetV = p("var").removePrefix("{").removeSuffix("}").ifBlank { "user_text" }
                    val trigger = if (isMulti) "button" else p("trigger").ifBlank { "keyboard" }
                    objects[name] = SimObject(
                        name = name,
                        x = ExprCompiler.compile(p("x").ifBlank { "0" }).evalFloat(emptyMap(), ExprEval.fallbackScope),
                        y = ExprCompiler.compile(p("y").ifBlank { "0" }).evalFloat(emptyMap(), ExprEval.fallbackScope),
                        width = pf("width", 260f).coerceAtLeast(1f),
                        height = pf("height", defaultH).coerceAtLeast(1f),
                        radius = pf("radius", 8f).coerceAtLeast(0f),
                        color = parseColor(p("color").ifBlank { "#1E293B" }),
                        textColor = parseColor(p("textColor").ifBlank { "#FFFFFF" }),
                        label = p("text"),
                        placeholder = p("placeholder").ifBlank { "Введите текст..." },
                        targetVar = targetV,
                        inputTrigger = trigger,
                        inputButton = p("button"),
                        isTextInput = true,
                        multiline = isMulti,
                        fontSize = pf("size", 15f),
                        bold = false,
                        tags = tags, physicsBody = physicsBody, hitbox = hitbox, zOrder = zOrder
                    )
                }
            }
            // Выполняем setup-блоки объекта
            val setupBlocks = block.children["setup"] ?: emptyList()
            if (setupBlocks.isNotEmpty()) {
                val dummyVars = mutableMapOf<String, String>()
                runScript(setupBlocks, dummyVars, objects, joysticks,
                    mutableMapOf(), log, errors,
                    allowDelay = false, physicsEnabledRef = { physicsEnabled },
                    setPhysicsEnabled = { physicsEnabled = it }, cameraRef = arrayOf(null))
            }
        }
        val cameraRef: Array<SimCamera?> = arrayOf(null)
        val sceneSwitchRef: Array<String?> = arrayOf(null)
        val backgroundColorRef: Array<Color> = arrayOf(Color(0xFF0F172A))
        val clearFocusRef: LongArray = longArrayOf(0L)
        val particles = mutableListOf<Particle>()
        val particleEmitters = mutableMapOf<String, ParticleEmitterState>()
        val screenShakeRef: Array<ScreenShakeState> = arrayOf(ScreenShakeState())
        val screenFlashRef: Array<ScreenFlashState> = arrayOf(ScreenFlashState())
        val onStartScripts = scripts.filter { it.event == ScriptEvent.ON_START }
        val funcMap = scripts.filter { it.event == ScriptEvent.FUNCTION }.associateBy { it.name }

        fun launchScript(scope: kotlinx.coroutines.CoroutineScope, script: Script) {
            scope.launch {
                if (sceneSwitchRef[0] != null) return@launch
                log += "Скрипт «${script.name}»"
                val localVars = script.localVars.orEmpty().associate { it.name to it.value }
                val vars = (localVars + globalVars).toMutableMap()
                val localTables = script.localTables.orEmpty().associate { it.name to it.entries.toMutableMap() }
                val allTables = (globalTables + localTables).toMutableMap<String, MutableMap<String, String>>()
                val evalScope = ExprScope(objects, joysticks, allTables, functions = funcMap)
                runScript(script.blocks.mapNotNull { it.deserialize() }, vars, objects, joysticks, allTables, log, errors,
                    allowDelay = true, physicsEnabledRef = { physicsEnabled }, setPhysicsEnabled = { physicsEnabled = it },
                    cameraRef = cameraRef, sceneSwitchRef = sceneSwitchRef,
                    particles = particles, particleEmitters = particleEmitters,
                    screenShakeRef = screenShakeRef, screenFlashRef = screenFlashRef,
                    backgroundColorRef = backgroundColorRef, clearFocusRef = clearFocusRef,
                    evalScopeIn = evalScope,
                    onUpdate = { onUpdate(SimState(objects.toMap(), joysticks.toMap(), globalVars.toMap(), allTables.mapValues { it.value.toMap() }, log.toList(), errors.toList(), physicsEnabled = physicsEnabled, camera = cameraRef[0], pendingSceneSwitch = sceneSwitchRef[0], sprites = sprites, projectId = projectId, backgroundColor = backgroundColorRef[0], particles = particles.toList(), particleEmitters = particleEmitters.toMap(), screenShake = screenShakeRef[0], screenFlash = screenFlashRef[0], clearFocusTrigger = clearFocusRef[0])) })
                vars.filterKeys { !it.startsWith("collision_") && !it.startsWith("joy_") && it !in localTables.keys }.forEach { (k, v) -> globalVars[k] = v }
                allTables.filterKeys { it !in localTables.keys }.forEach { (k, v) -> globalTables[k] = v }
            }
        }

        if (getLatestState != null && backgroundScope == null) {
            return runOnStartLive(
                onStartScripts, scripts, getLatestState, onUpdate,
                SimState(objects = objects.toMap(), joysticks = joysticks.toMap(), globalVars = globalVars.toMap(),
                    tables = globalTables.mapValues { it.value.toMap() }, log = log.toList(), errors = errors.toList(),
                    physicsEnabled = physicsEnabled, camera = cameraRef[0], sprites = sprites, projectId = projectId,
                    backgroundColor = backgroundColorRef[0])
            )
        }

        if (backgroundScope != null) {
            onStartScripts.forEach { launchScript(backgroundScope, it) }
        } else {
            coroutineScope {
                onStartScripts.forEach { launchScript(this, it) }
            }
        }

        bindEventScripts(scripts, objects, errors, warnMissing = false)

        return SimState(objects = objects, joysticks = joysticks, globalVars = globalVars,
            tables = globalTables.mapValues { it.value.toMap() }, log = log, errors = errors, isStopped = false,
            physicsEnabled = physicsEnabled, camera = cameraRef[0], pendingSceneSwitch = sceneSwitchRef[0],
            sprites = sprites, projectId = projectId, backgroundColor = backgroundColorRef[0],
            particles = particles.toList(), particleEmitters = particleEmitters.toMap(),
            screenShake = screenShakeRef[0], screenFlash = screenFlashRef[0],
            clearFocusTrigger = clearFocusRef[0])
    }

    /**
     * Стартовые скрипты в «живом» режиме: каждый работает поверх общего живого состояния
     * (как скрипты касаний и столкновений), а не над собственной изолированной копией сцены.
     * Так бесконечный таймер в стартовом скрипте не мешает физике, не откатывает изменения
     * других скриптов, а события касаний и столкновений привязываются сразу, не дожидаясь
     * окончания всех стартовых скриптов. Переход на другую сцену останавливает остальные.
     */
    private suspend fun runOnStartLive(
        onStartScripts: List<Script>,
        scripts: List<Script>,
        getLatestState: () -> SimState,
        onUpdate: (SimState) -> Unit,
        initial: SimState
    ): SimState {
        val initialObjects = initial.objects.toMutableMap()
        val initialErrors = initial.errors.toMutableList()
        bindEventScripts(scripts, initialObjects, initialErrors, warnMissing = false)
        onUpdate(initial.copy(objects = initialObjects, errors = initialErrors))

        var switched: SimState? = null
        coroutineScope {
            val scope = this
            onStartScripts.forEach { script ->
                launch {
                    if (switched != null) return@launch
                    val result = runScriptOnState(
                        script, scripts, getLatestState(), onUpdate = onUpdate,
                        getLatestState = getLatestState, logLabel = "Скрипт «${script.name}»"
                    )
                    if (result.pendingSceneSwitch != null) {
                        if (switched == null) {
                            switched = result
                            scope.coroutineContext.cancelChildren()
                        }
                    } else if (switched == null) {
                        onUpdate(result.copy(isStopped = false))
                    }
                }
            }
        }
        return switched ?: getLatestState()
    }

    fun bindEventScripts(
        scripts: List<Script>,
        objects: MutableMap<String, SimObject>,
        errors: MutableList<String>,
        warnMissing: Boolean = false
    ) {
        fun bindToObjects(event: ScriptEvent, assign: SimObject.(String) -> SimObject) {
            scripts.filter { it.event == event }.forEach { script ->
                val target = script.eventTarget.trim()
                if (target.isBlank()) return@forEach
                val matched = getMatchingObjects(target, objects).map { it.first }
                if (matched.isEmpty() && warnMissing) {
                    val msg = "Скрипт «${script.name}»: объект/тег «$target» не найден для события ${event.name}"
                    if (msg !in errors && errors.size < 50) errors += msg
                }
                matched.forEach { name -> objects[name]?.let { objects[name] = it.assign(script.id) } }
            }
        }
        bindToObjects(ScriptEvent.ON_TAP)          { id -> if (tapScriptId != id) copy(tapScriptId = id) else this }
        bindToObjects(ScriptEvent.ON_HOLD)         { id -> if (holdScriptId != id) copy(holdScriptId = id) else this }
        bindToObjects(ScriptEvent.ON_COLLISION)    { id -> if (collisionScriptId != id) copy(collisionScriptId = id) else this }
        bindToObjects(ScriptEvent.ON_COLLISION_END){ id -> if (collisionEndScriptId != id) copy(collisionEndScriptId = id) else this }
    }

    suspend fun runTap(scriptId: String, scripts: List<Script>, currentState: SimState, onUpdate: ((SimState) -> Unit)? = null, getLatestState: (() -> SimState)? = null): SimState {
        if (currentState.isStopped) return currentState
        val script = scripts.find { it.id == scriptId } ?: return currentState
        return runScriptOnState(script, scripts, currentState, onUpdate, getLatestState = getLatestState)
    }

    suspend fun runHold(scriptId: String, scripts: List<Script>, currentState: SimState, onUpdate: ((SimState) -> Unit)? = null, getLatestState: (() -> SimState)? = null): SimState {
        if (currentState.isStopped) return currentState
        val script = scripts.find { it.id == scriptId } ?: return currentState
        return runScriptOnState(script, scripts, currentState, onUpdate, getLatestState = getLatestState)
    }

    suspend fun runCollision(scriptId: String, scripts: List<Script>, currentState: SimState, otherName: String = "", selfName: String = "", onUpdate: ((SimState) -> Unit)? = null, getLatestState: (() -> SimState)? = null): SimState {
        if (currentState.isStopped) return currentState
        val script = scripts.find { it.id == scriptId } ?: return currentState
        return runScriptOnState(script, scripts, currentState, onUpdate = onUpdate, collisionTarget = otherName, collisionSelf = selfName, getLatestState = getLatestState)
    }

    fun physicsTick(state: SimState): Triple<SimState, Set<Pair<String,String>>, Set<Pair<String,String>>> {
        val (afterPhysics, newCols, endedCols) = PhysicsWorld.tick(state)

        // 1. Анимации спрайтов
        val animObjects = ParticleSystem.tickAnimations(afterPhysics.objects, PhysicsWorld.DT)

        // 2. Частицы и эмиттеры
        val (nextParticles, nextEmitters) = ParticleSystem.tick(
            afterPhysics.particles, afterPhysics.particleEmitters, animObjects, PhysicsWorld.DT
        )

        // 3. Тряска экрана и вспышка
        val nextShake = ParticleSystem.tickShake(afterPhysics.screenShake, PhysicsWorld.DT)
        val nextFlash = ParticleSystem.tickFlash(afterPhysics.screenFlash, PhysicsWorld.DT)

        val updated = afterPhysics.copy(
            objects = animObjects,
            particles = nextParticles,
            particleEmitters = nextEmitters,
            screenShake = nextShake,
            screenFlash = nextFlash
        )

        return Triple(updated, newCols, endedCols)
    }

    fun getMatchingObjects(targetPattern: String, objects: Map<String, SimObject>): List<Pair<String, SimObject>> {
        val clean = targetPattern.trim()
        if (clean.isBlank()) return emptyList()
        val parts = clean.split(",").map { it.trim() }.filter { it.isNotBlank() }
        val result = mutableListOf<Pair<String, SimObject>>()
        for (part in parts) {
            if (part.equals("all", ignoreCase = true) || part == "*") {
                result.addAll(objects.entries.map { it.key to it.value })
            } else if (part.startsWith("#")) {
                val tag = part.removePrefix("#").trim().lowercase()
                result.addAll(objects.entries.filter { (_, obj) ->
                    obj.tags.any { it.trim().removePrefix("#").lowercase() == tag }
                }.map { it.key to it.value })
            } else {
                val direct = objects[part]
                if (direct != null) {
                    result.add(part to direct)
                } else {
                    val found = objects.entries.firstOrNull { it.key.trim().equals(part, ignoreCase = true) }
                    if (found != null) result.add(found.key to found.value)
                }
            }
        }
        return result.distinctBy { it.first }
    }

    fun tickJoysticks(sim: SimState): SimState {
        var state = sim
        for ((_, joy) in state.joysticks) {
            if (joy.pointerId == null) continue
            val len = kotlin.math.hypot(joy.knobDx, joy.knobDy)
            if (len <= 0.05f) continue
            val targets = getMatchingObjects(joy.targetObject, state.objects)
            if (targets.isEmpty()) continue

            val updated = state.objects.toMutableMap()
            for ((name, target) in targets) {
                val body = target.physicsBody
                if (body != null && body.isStatic) continue
                if (body != null && !state.physicsEnabled) continue
                val newTarget = if (joy.directional) {
                    val newRot = (Math.toDegrees(kotlin.math.atan2(-joy.knobDy.toDouble(), joy.knobDx.toDouble())) + 90.0).toFloat()
                    val rad = Math.toRadians(newRot.toDouble() - 90.0)
                    target.copy(
                        x = target.x + (kotlin.math.cos(rad) * len * joy.speed).toFloat(),
                        y = target.y + (kotlin.math.sin(-rad) * len * joy.speed).toFloat(),
                        rotation = newRot
                    )
                } else if (body != null && body.enabled) {
                    target.copy(physicsBody = body.copy(velocityX = joy.knobDx * joy.speed, velocityY = joy.knobDy * joy.speed))
                } else {
                    target.copy(x = target.x + joy.knobDx * joy.speed, y = target.y + joy.knobDy * joy.speed)
                }
                updated[name] = newTarget
            }
            state = state.copy(objects = updated)
        }
        return state
    }

    fun tickCamera(state: SimState): SimState {
        val cam = state.camera ?: return state
        if (!cam.enabled) return state

        // Плавное обновление масштаба камеры (зум)
        val zs = cam.zoomSmoothing.coerceIn(0.01f, 1f)
        val newZoom = if (cam.zoomSmoothing >= 1f) cam.targetZoom else (cam.zoom + (cam.targetZoom - cam.zoom) * zs)

        if (cam.targetName.isBlank()) {
            return if (newZoom != cam.zoom) state.copy(camera = cam.copy(zoom = newZoom)) else state
        }
        val targets = getMatchingObjects(cam.targetName, state.objects)
        if (targets.isEmpty()) {
            return if (newZoom != cam.zoom) state.copy(camera = cam.copy(zoom = newZoom)) else state
        }

        var targetX = if (targets.size == 1) targets[0].second.x else targets.map { it.second.x }.average().toFloat()
        var targetY = if (targets.size == 1) targets[0].second.y else targets.map { it.second.y }.average().toFloat()
        if (cam.boundMinX != null && cam.boundMaxX != null) {
            targetX = targetX.coerceIn(minOf(cam.boundMinX, cam.boundMaxX), maxOf(cam.boundMinX, cam.boundMaxX))
        }
        if (cam.boundMinY != null && cam.boundMaxY != null) {
            targetY = targetY.coerceIn(minOf(cam.boundMinY, cam.boundMaxY), maxOf(cam.boundMinY, cam.boundMaxY))
        }

        val targetOffX = -targetX
        val targetOffY = targetY
        val s = cam.smoothing.coerceIn(0.01f, 1f)
        val newCam = cam.copy(
            offsetX = cam.offsetX + (targetOffX - cam.offsetX) * s,
            offsetY = cam.offsetY + (targetOffY - cam.offsetY) * s,
            zoom = newZoom
        )
        return state.copy(camera = newCam)
    }

    suspend fun runScriptOnState(
        script: Script,
        scripts: List<Script>,
        currentState: SimState,
        onUpdate: ((SimState) -> Unit)? = null,
        collisionTarget: String = "",
        collisionSelf: String = "",
        getLatestState: (() -> SimState)? = null,
        logLabel: String? = null
    ): SimState {
        val objects = currentState.objects.toMutableMap()
        val joysticks = currentState.joysticks.toMutableMap()
        val log = currentState.log.toMutableList()
        val errors = currentState.errors.toMutableList()
        val globalVars = currentState.globalVars.toMutableMap()
        val localVars = script.localVars.orEmpty().associate { it.name to it.value }
        val vars = (localVars + globalVars).toMutableMap()
        currentState.objects.values.filter { it.isTextInput }.forEach { inputObj ->
            val cleanVar = inputObj.targetVar.removePrefix("{").removeSuffix("}").trim()
            if (cleanVar.isNotBlank() && (cleanVar !in vars || vars[cleanVar].isNullOrEmpty() || vars[cleanVar] == "0")) {
                vars[cleanVar] = inputObj.label
            }
        }
        if (currentState.sprites.isNotEmpty()) ExprEval.sprites = currentState.sprites

        if (collisionTarget.isNotBlank()) {
            val other = objects[collisionTarget]
            val self  = if (collisionSelf.isNotBlank()) objects[collisionSelf] else null
            vars["collision_other"]    = collisionTarget
            vars["collision_name"]     = collisionTarget
            vars["collision_x"]        = other?.x?.let { fmt1(it) } ?: "0"
            vars["collision_y"]        = other?.y?.let { fmt1(it) } ?: "0"
            vars["collision_width"]    = other?.width?.let { fmt1(it) } ?: "0"
            vars["collision_height"]   = other?.height?.let { fmt1(it) } ?: "0"
            vars["collision_rotation"] = other?.rotation?.let { fmt1(it) } ?: "0"
            vars["collision_self"]          = collisionSelf
            vars["collision_self_x"]        = self?.x?.let { fmt1(it) } ?: "0"
            vars["collision_self_y"]        = self?.y?.let { fmt1(it) } ?: "0"
            vars["collision_self_width"]    = self?.width?.let { fmt1(it) } ?: "0"
            vars["collision_self_height"]   = self?.height?.let { fmt1(it) } ?: "0"
            vars["collision_self_rotation"] = self?.rotation?.let { fmt1(it) } ?: "0"
        }

        val localTables = script.localTables.orEmpty().associate { it.name to it.entries.toMutableMap() }
        val allTables = ((getLatestState?.invoke() ?: currentState).tables.mapValues { it.value.toMutableMap() } + localTables).toMutableMap<String, MutableMap<String, String>>()
        var physicsEnabled = currentState.physicsEnabled
        val cameraRef: Array<SimCamera?> = arrayOf(currentState.camera)
        val cameraModifiedRef: BooleanArray = booleanArrayOf(false)
        val sceneSwitchRef: Array<String?> = arrayOf(null)
        val particles = currentState.particles.toMutableList()
        val particleEmitters = currentState.particleEmitters.toMutableMap()
        val screenShakeRef: Array<ScreenShakeState> = arrayOf(currentState.screenShake)
        val screenFlashRef: Array<ScreenFlashState> = arrayOf(currentState.screenFlash)
        val backgroundColorRef: Array<Color> = arrayOf(currentState.backgroundColor)
        val clearFocusRef: LongArray = longArrayOf(currentState.clearFocusTrigger)
        val funcMap = scripts.filter { it.event == ScriptEvent.FUNCTION }.associateBy { it.name }
        val evalScope = ExprScope(objects, joysticks, allTables, functions = funcMap)

        val deletedObjects = mutableSetOf<String>()
        val deletedJoysticks = mutableSetOf<String>()
        val modifiedFields = mutableMapOf<String, MutableSet<String>>()
        // Объекты, известные скрипту на момент последней синхронизации с живым состоянием.
        // Объект из этого набора, которого уже нет в живом состоянии, удалил кто-то другой —
        // его нельзя «воскрешать». Новый объект (создан этим скриптом после синхронизации) — добавляем.
        var syncedObjectNames: Set<String> = currentState.objects.keys

        fun buildMergedState(base: SimState): SimState {
            val mergedObjects = base.objects.toMutableMap()
            deletedObjects.forEach { mergedObjects.remove(it) }
            objects.forEach { (name, scriptObj) ->
                val liveObj = mergedObjects[name]
                if (liveObj != null) {
                    val fields = modifiedFields[name] ?: emptySet()
                    if (fields.isNotEmpty()) {
                        mergedObjects[name] = liveObj.copy(
                            visible = if ("visible" in fields) scriptObj.visible else liveObj.visible,
                            alpha = if ("alpha" in fields) scriptObj.alpha else liveObj.alpha,
                            touchEnabled = if ("touchEnabled" in fields) scriptObj.touchEnabled else liveObj.touchEnabled,
                            label = if ("label" in fields) scriptObj.label else liveObj.label,
                            fontSize = if ("fontSize" in fields) scriptObj.fontSize else liveObj.fontSize,
                            bold = if ("bold" in fields) scriptObj.bold else liveObj.bold,
                            textColor = if ("textColor" in fields) scriptObj.textColor else liveObj.textColor,
                            color = if ("color" in fields) scriptObj.color else liveObj.color,
                            tags = if ("tags" in fields) scriptObj.tags else liveObj.tags,
                            spriteName = if ("sprite" in fields) scriptObj.spriteName else liveObj.spriteName,
                            spriteAlpha = if ("spriteAlpha" in fields || "sprite" in fields) scriptObj.spriteAlpha else liveObj.spriteAlpha,
                            spriteScaleX = if ("spriteScaleX" in fields || "sprite" in fields) scriptObj.spriteScaleX else liveObj.spriteScaleX,
                            spriteScaleY = if ("spriteScaleY" in fields || "sprite" in fields) scriptObj.spriteScaleY else liveObj.spriteScaleY,
                            spriteCropX = if ("spriteCrop" in fields || "cropX" in fields) scriptObj.spriteCropX else liveObj.spriteCropX,
                            spriteCropY = if ("spriteCrop" in fields || "cropY" in fields) scriptObj.spriteCropY else liveObj.spriteCropY,
                            spriteCropW = if ("spriteCrop" in fields || "cropW" in fields) scriptObj.spriteCropW else liveObj.spriteCropW,
                            spriteCropH = if ("spriteCrop" in fields || "cropH" in fields) scriptObj.spriteCropH else liveObj.spriteCropH,
                            animCols = if ("anim" in fields) scriptObj.animCols else liveObj.animCols,
                            animRows = if ("anim" in fields) scriptObj.animRows else liveObj.animRows,
                            animFps = if ("anim" in fields) scriptObj.animFps else liveObj.animFps,
                            animStartFrame = if ("anim" in fields) scriptObj.animStartFrame else liveObj.animStartFrame,
                            animEndFrame = if ("anim" in fields) scriptObj.animEndFrame else liveObj.animEndFrame,
                            animLoop = if ("anim" in fields) scriptObj.animLoop else liveObj.animLoop,
                            animPlaying = if ("anim" in fields) scriptObj.animPlaying else liveObj.animPlaying,
                            animCurrentFrame = if ("anim" in fields) scriptObj.animCurrentFrame else liveObj.animCurrentFrame,
                            animElapsed = if ("anim" in fields) scriptObj.animElapsed else liveObj.animElapsed,
                            animOffsetX = if ("anim" in fields) scriptObj.animOffsetX else liveObj.animOffsetX,
                            animOffsetY = if ("anim" in fields) scriptObj.animOffsetY else liveObj.animOffsetY,
                            animSpacingX = if ("anim" in fields) scriptObj.animSpacingX else liveObj.animSpacingX,
                            animSpacingY = if ("anim" in fields) scriptObj.animSpacingY else liveObj.animSpacingY,
                            animFrameWidth = if ("anim" in fields) scriptObj.animFrameWidth else liveObj.animFrameWidth,
                            animFrameHeight = if ("anim" in fields) scriptObj.animFrameHeight else liveObj.animFrameHeight,
                            zOrder = if ("zOrder" in fields || "layer" in fields) scriptObj.zOrder else liveObj.zOrder,
                            collisionIgnore = if ("collisionIgnore" in fields) scriptObj.collisionIgnore else liveObj.collisionIgnore,
                            width = if ("width" in fields) scriptObj.width else liveObj.width,
                            height = if ("height" in fields) scriptObj.height else liveObj.height,
                            radius = if ("radius" in fields) scriptObj.radius else liveObj.radius,
                            rotation = if ("rotation" in fields) scriptObj.rotation else liveObj.rotation,
                            x = if ("x" in fields) scriptObj.x else liveObj.x,
                            y = if ("y" in fields) scriptObj.y else liveObj.y,
                            physicsBody = if ("physicsBody" in fields || fields.any { it.startsWith("physics_") }) scriptObj.physicsBody else liveObj.physicsBody,
                            hitbox = if ("hitbox" in fields) scriptObj.hitbox else liveObj.hitbox,
                            isTextInput = if ("isTextInput" in fields) scriptObj.isTextInput else liveObj.isTextInput,
                            multiline = if ("multiline" in fields) scriptObj.multiline else liveObj.multiline,
                            placeholder = if ("placeholder" in fields) scriptObj.placeholder else liveObj.placeholder,
                            targetVar = if ("targetVar" in fields) scriptObj.targetVar else liveObj.targetVar,
                            inputTrigger = if ("inputTrigger" in fields) scriptObj.inputTrigger else liveObj.inputTrigger,
                            inputButton = if ("inputButton" in fields) scriptObj.inputButton else liveObj.inputButton
                        )
                    }
                } else if (name !in syncedObjectNames) {
                    mergedObjects[name] = scriptObj
                }
            }

            val mergedJoysticks = base.joysticks.toMutableMap()
            deletedJoysticks.forEach { mergedJoysticks.remove(it) }
            joysticks.forEach { (name, scriptJoy) ->
                val liveJoy = mergedJoysticks[name]
                if (liveJoy != null) {
                    mergedJoysticks[name] = liveJoy.copy(visible = scriptJoy.visible)
                } else if (name !in currentState.joysticks) {
                    mergedJoysticks[name] = scriptJoy
                }
            }

            bindEventScripts(scripts, mergedObjects, errors, warnMissing = false)

            val updatedGlobalVars = base.globalVars.toMutableMap()
            vars.forEach { (k, v) ->
                if (!k.startsWith("collision_") && !k.startsWith("joy_") && k !in localTables.keys) {
                    updatedGlobalVars[k] = v
                }
            }

            val liveCam = base.camera
            val scriptCam = cameraRef[0]
            val mergedCamera = if (cameraModifiedRef[0] && scriptCam != null) {
                if (liveCam != null) {
                    liveCam.copy(
                        name = scriptCam.name,
                        targetName = scriptCam.targetName,
                        smoothing = scriptCam.smoothing,
                        uiTags = scriptCam.uiTags,
                        enabled = scriptCam.enabled,
                        boundMinX = scriptCam.boundMinX,
                        boundMaxX = scriptCam.boundMaxX,
                        boundMinY = scriptCam.boundMinY,
                        boundMaxY = scriptCam.boundMaxY,
                        targetZoom = scriptCam.targetZoom,
                        zoomSmoothing = scriptCam.zoomSmoothing,
                        zoom = if (scriptCam.zoomSmoothing >= 0.99f) scriptCam.targetZoom else liveCam.zoom
                    )
                } else scriptCam
            } else liveCam

            return base.copy(
                objects = mergedObjects,
                joysticks = mergedJoysticks,
                globalVars = updatedGlobalVars,
                tables = allTables.mapValues { it.value.toMap() },
                log = log.toList(),
                errors = errors.toList(),
                physicsEnabled = physicsEnabled,
                camera = mergedCamera,
                pendingSceneSwitch = sceneSwitchRef[0],
                backgroundColor = backgroundColorRef[0],
                particles = particles.toList(),
                particleEmitters = particleEmitters.toMap(),
                screenShake = if (screenShakeRef[0] != currentState.screenShake) screenShakeRef[0] else base.screenShake,
                screenFlash = if (screenFlashRef[0] != currentState.screenFlash) screenFlashRef[0] else base.screenFlash,
                clearFocusTrigger = clearFocusRef[0]
            )
        }

        // Долгий скрипт (таймер, ожидание) после каждой паузы подтягивает живое состояние.
        // Всё, что он изменил до паузы, уже опубликовано через onUpdate, поэтому его копия
        // объектов, переменных и таблиц заменяется живой: иначе он затёр бы своим устаревшим
        // снимком физику, удаления и переменные, изменённые другими скриптами за время паузы.
        val localVarNames = localVars.keys
        val syncingLatestState: (() -> SimState)? = getLatestState?.let { latest ->
            {
                val live = latest()
                if (onUpdate != null) {
                    modifiedFields.clear()
                    deletedObjects.forEach { objects.remove(it) }
                    deletedObjects.clear()
                    deletedJoysticks.forEach { joysticks.remove(it) }
                    deletedJoysticks.clear()
                    objects.keys.retainAll(live.objects.keys)
                    syncedObjectNames = live.objects.keys
                    live.globalVars.forEach { (k, v) -> if (k !in localVarNames) vars[k] = v }
                    live.tables.forEach { (name, entries) ->
                        if (name !in localTables) allTables[name] = entries.toMutableMap()
                    }
                }
                live
            }
        }

        log += logLabel ?: if (collisionTarget.isNotBlank()) "Коллизия -> «${script.name}» (с «$collisionTarget»)" else "Касание -> «${script.name}»"
        val continued = runScript(script.blocks.mapNotNull { it.deserialize() }, vars, objects, joysticks, allTables, log, errors, allowDelay = true,
            physicsEnabledRef = { physicsEnabled }, setPhysicsEnabled = { physicsEnabled = it },
            cameraRef = cameraRef, cameraModifiedRef = cameraModifiedRef, sceneSwitchRef = sceneSwitchRef,
            particles = particles, particleEmitters = particleEmitters,
            screenShakeRef = screenShakeRef, screenFlashRef = screenFlashRef,
            backgroundColorRef = backgroundColorRef, clearFocusRef = clearFocusRef,
            getLatestState = syncingLatestState,
            deletedObjects = deletedObjects, deletedJoysticks = deletedJoysticks,
            modifiedFields = modifiedFields,
            evalScopeIn = evalScope,
            onUpdate = if (onUpdate != null) {
                {
                    val currentLatest = getLatestState?.invoke() ?: currentState
                    onUpdate(buildMergedState(currentLatest))
                }
            } else null
        )
        vars.filterKeys { !it.startsWith("collision_") && !it.startsWith("joy_") && it !in localTables.keys }.forEach { (k, v) -> globalVars[k] = v }

        val baseState = getLatestState?.invoke() ?: currentState
        return buildMergedState(baseState).copy(isStopped = !continued)
    }

    private suspend fun runScript(
        blocks: List<BlockDef>,
        vars: MutableMap<String, String>,
        objects: MutableMap<String, SimObject>,
        joysticks: MutableMap<String, JoystickState>,
        tables: MutableMap<String, MutableMap<String, String>>,
        log: MutableList<String>,
        errors: MutableList<String>,
        allowDelay: Boolean = true,
        physicsEnabledRef: () -> Boolean = { true },
        setPhysicsEnabled: (Boolean) -> Unit = {},
        cameraRef: Array<SimCamera?> = arrayOf(null),
        cameraModifiedRef: BooleanArray = BooleanArray(1),
        sceneSwitchRef: Array<String?> = arrayOf(null),
        particles: MutableList<Particle> = mutableListOf(),
        particleEmitters: MutableMap<String, ParticleEmitterState> = mutableMapOf(),
        screenShakeRef: Array<ScreenShakeState> = arrayOf(ScreenShakeState()),
        screenFlashRef: Array<ScreenFlashState> = arrayOf(ScreenFlashState()),
        backgroundColorRef: Array<Color> = arrayOf(Color(0xFF0F172A)),
        clearFocusRef: LongArray = LongArray(1),
        returnValRef: Array<String?> = arrayOf(null),
        callDepth: Int = 0,
        getLatestState: (() -> SimState)? = null,
        deletedObjects: MutableSet<String> = mutableSetOf(),
        deletedJoysticks: MutableSet<String> = mutableSetOf(),
        modifiedFields: MutableMap<String, MutableSet<String>> = mutableMapOf(),
        evalScopeIn: ExprScope? = null,
        onUpdate: (() -> Unit)? = null
    ): Boolean {
        val evalScope = evalScopeIn ?: ExprScope(objects, joysticks, tables)
        val compiled = BlockCompiler.compile(blocks)
        return executeCompiled(
            compiled, vars, objects, joysticks, tables, log, errors,
            allowDelay, physicsEnabledRef, setPhysicsEnabled, cameraRef, cameraModifiedRef, sceneSwitchRef,
            particles, particleEmitters, screenShakeRef, screenFlashRef, backgroundColorRef, clearFocusRef,
            returnValRef, callDepth,
            getLatestState, deletedObjects, deletedJoysticks, modifiedFields, evalScope, onUpdate
        )
    }

    /**
     * Сливает объект, "разбуженный" после wait/delay: поля, которые сам скрипт менял до паузы
     * (перечислены в [fields], собранных в modifiedFields), берутся из currentObj — локальной
     * копии скрипта; всё остальное берётся из live — актуального состояния объекта, которое
     * могло измениться за время паузы благодаря другим скриптам или физике.
     * Набор полей должен зеркалить buildMergedState() в runScriptOnState.
     */
    private fun mergeAwaitedObject(currentObj: SimObject, liveObj: SimObject, fields: Set<String>): SimObject = currentObj.copy(
        x = if ("x" in fields) currentObj.x else liveObj.x,
        y = if ("y" in fields) currentObj.y else liveObj.y,
        rotation = if ("rotation" in fields) currentObj.rotation else liveObj.rotation,
        visible = if ("visible" in fields) currentObj.visible else liveObj.visible,
        alpha = if ("alpha" in fields) currentObj.alpha else liveObj.alpha,
        touchEnabled = if ("touchEnabled" in fields) currentObj.touchEnabled else liveObj.touchEnabled,
        label = if ("label" in fields) currentObj.label else liveObj.label,
        fontSize = if ("fontSize" in fields) currentObj.fontSize else liveObj.fontSize,
        bold = if ("bold" in fields) currentObj.bold else liveObj.bold,
        textColor = if ("textColor" in fields) currentObj.textColor else liveObj.textColor,
        color = if ("color" in fields) currentObj.color else liveObj.color,
        tags = if ("tags" in fields) currentObj.tags else liveObj.tags,
        spriteName = if ("sprite" in fields) currentObj.spriteName else liveObj.spriteName,
        spriteAlpha = if ("spriteAlpha" in fields || "sprite" in fields) currentObj.spriteAlpha else liveObj.spriteAlpha,
        spriteScaleX = if ("spriteScaleX" in fields || "sprite" in fields) currentObj.spriteScaleX else liveObj.spriteScaleX,
        spriteScaleY = if ("spriteScaleY" in fields || "sprite" in fields) currentObj.spriteScaleY else liveObj.spriteScaleY,
        spriteCropX = if ("spriteCrop" in fields || "cropX" in fields) currentObj.spriteCropX else liveObj.spriteCropX,
        spriteCropY = if ("spriteCrop" in fields || "cropY" in fields) currentObj.spriteCropY else liveObj.spriteCropY,
        spriteCropW = if ("spriteCrop" in fields || "cropW" in fields) currentObj.spriteCropW else liveObj.spriteCropW,
        spriteCropH = if ("spriteCrop" in fields || "cropH" in fields) currentObj.spriteCropH else liveObj.spriteCropH,
        animCols = if ("anim" in fields) currentObj.animCols else liveObj.animCols,
        animRows = if ("anim" in fields) currentObj.animRows else liveObj.animRows,
        animFps = if ("anim" in fields) currentObj.animFps else liveObj.animFps,
        animStartFrame = if ("anim" in fields) currentObj.animStartFrame else liveObj.animStartFrame,
        animEndFrame = if ("anim" in fields) currentObj.animEndFrame else liveObj.animEndFrame,
        animLoop = if ("anim" in fields) currentObj.animLoop else liveObj.animLoop,
        animPlaying = if ("anim" in fields) currentObj.animPlaying else liveObj.animPlaying,
        animCurrentFrame = if ("anim" in fields) currentObj.animCurrentFrame else liveObj.animCurrentFrame,
        animElapsed = if ("anim" in fields) currentObj.animElapsed else liveObj.animElapsed,
        animOffsetX = if ("anim" in fields) currentObj.animOffsetX else liveObj.animOffsetX,
        animOffsetY = if ("anim" in fields) currentObj.animOffsetY else liveObj.animOffsetY,
        animSpacingX = if ("anim" in fields) currentObj.animSpacingX else liveObj.animSpacingX,
        animSpacingY = if ("anim" in fields) currentObj.animSpacingY else liveObj.animSpacingY,
        animFrameWidth = if ("anim" in fields) currentObj.animFrameWidth else liveObj.animFrameWidth,
        animFrameHeight = if ("anim" in fields) currentObj.animFrameHeight else liveObj.animFrameHeight,
        zOrder = if ("zOrder" in fields || "layer" in fields) currentObj.zOrder else liveObj.zOrder,
        collisionIgnore = if ("collisionIgnore" in fields) currentObj.collisionIgnore else liveObj.collisionIgnore,
        width = if ("width" in fields) currentObj.width else liveObj.width,
        height = if ("height" in fields) currentObj.height else liveObj.height,
        radius = if ("radius" in fields) currentObj.radius else liveObj.radius,
        physicsBody = if ("physicsBody" in fields || fields.any { it.startsWith("physics_") }) currentObj.physicsBody else liveObj.physicsBody,
        hitbox = if ("hitbox" in fields) currentObj.hitbox else liveObj.hitbox,
        isTextInput = if ("isTextInput" in fields) currentObj.isTextInput else liveObj.isTextInput,
        multiline = if ("multiline" in fields) currentObj.multiline else liveObj.multiline,
        placeholder = if ("placeholder" in fields) currentObj.placeholder else liveObj.placeholder,
        targetVar = if ("targetVar" in fields) currentObj.targetVar else liveObj.targetVar,
        inputTrigger = if ("inputTrigger" in fields) currentObj.inputTrigger else liveObj.inputTrigger,
        inputButton = if ("inputButton" in fields) currentObj.inputButton else liveObj.inputButton
    )

    private suspend fun executeCompiled(
        instructions: List<CompiledBlock>,
        vars: MutableMap<String, String>,
        objects: MutableMap<String, SimObject>,
        joysticks: MutableMap<String, JoystickState>,
        tables: MutableMap<String, MutableMap<String, String>>,
        log: MutableList<String>,
        errors: MutableList<String>,
        allowDelay: Boolean,
        physicsEnabledRef: () -> Boolean,
        setPhysicsEnabled: (Boolean) -> Unit,
        cameraRef: Array<SimCamera?>,
        cameraModifiedRef: BooleanArray = BooleanArray(1),
        sceneSwitchRef: Array<String?>,
        particles: MutableList<Particle> = mutableListOf(),
        particleEmitters: MutableMap<String, ParticleEmitterState> = mutableMapOf(),
        screenShakeRef: Array<ScreenShakeState> = arrayOf(ScreenShakeState()),
        screenFlashRef: Array<ScreenFlashState> = arrayOf(ScreenFlashState()),
        backgroundColorRef: Array<Color> = arrayOf(Color(0xFF0F172A)),
        clearFocusRef: LongArray = LongArray(1),
        returnValRef: Array<String?> = arrayOf(null),
        callDepth: Int = 0,
        getLatestState: (() -> SimState)?,
        deletedObjects: MutableSet<String>,
        deletedJoysticks: MutableSet<String>,
        modifiedFields: MutableMap<String, MutableSet<String>>,
        evalScope: ExprScope,
        onUpdate: (() -> Unit)?
    ): Boolean {
        val ctx = ExecContext(
            vars, objects, joysticks, tables, log, errors, allowDelay, physicsEnabledRef, setPhysicsEnabled,
            cameraRef, cameraModifiedRef, sceneSwitchRef, particles, particleEmitters, screenShakeRef,
            screenFlashRef, backgroundColorRef, clearFocusRef, returnValRef, callDepth, getLatestState,
            deletedObjects, deletedJoysticks, modifiedFields, evalScope, onUpdate
        )
        fun recordError(msg: String) = ctx.recordError(msg)

        evalScope.customFuncEvaluator = { name, args, scope ->
            val funcScript = scope.functions[name]
            if (funcScript != null) {
                if (callDepth >= 50) {
                    recordError("Превышен лимит рекурсии вызова функции «$name» (макс. 50)")
                    ""
                } else {
                    val paramNames = if (!funcScript.functionParams.isNullOrEmpty()) {
                        funcScript.functionParams
                    } else {
                        funcScript.eventTarget.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    }
                    val funcLocalVars = funcScript.localVars.orEmpty().associate { it.name to it.value }.toMutableMap()
                    val funcVars = (vars + funcLocalVars).toMutableMap()
                    paramNames.forEachIndexed { i, pName ->
                        if (i < args.size) funcVars[pName] = args[i]
                    }
                    val funcRetRef = arrayOf<String?>(null)
                    val compiledFunc = BlockCompiler.compile(funcScript.blocks.mapNotNull { it.deserialize() })
                    kotlinx.coroutines.runBlocking {
                        executeCompiled(
                            compiledFunc, funcVars, objects, joysticks, tables, log, errors,
                            allowDelay = false, physicsEnabledRef, setPhysicsEnabled, cameraRef, cameraModifiedRef, sceneSwitchRef,
                            particles, particleEmitters, screenShakeRef, screenFlashRef, backgroundColorRef, clearFocusRef,
                            returnValRef = funcRetRef, callDepth = callDepth + 1,
                            getLatestState = getLatestState, deletedObjects = deletedObjects, deletedJoysticks = deletedJoysticks,
                            modifiedFields = modifiedFields, evalScope = scope, onUpdate = null
                        )
                    }
                    funcVars.forEach { (k, v) ->
                        if (k !in funcLocalVars.keys && k !in paramNames && !k.startsWith("collision_")) {
                            vars[k] = v
                        }
                    }
                    funcRetRef[0] ?: "0"
                }
            } else ""
        }

        val loopCounters = mutableMapOf<String, Int>()
        val savedLoopVars = mutableMapOf<String, String?>()
        var pc = 0

        while (pc < instructions.size) {
            when (val inst = instructions[pc]) {





















































                is CompiledBlock.SceneSwitch -> {
                    val sName = inst.sceneExpr.evalString(vars, evalScope).trim()
                    if (sName.isNotBlank()) {
                        sceneSwitchRef[0] = sName
                        return false
                    }
                    pc++
                }

                is CompiledBlock.SimStop -> {
                    return false
                }

                // ── Управление переходами ─────────────────────────────────────────
                is CompiledBlock.JumpIfFalse -> {
                    val cond = inst.condition.evaluate(vars, evalScope)
                    if (!cond) {
                        pc = inst.targetPc
                    } else {
                        pc++
                    }
                }

                is CompiledBlock.Jump -> {
                    pc = inst.targetPc
                }

                is CompiledBlock.ForLoopStart -> {
                    val strVal = inst.countExpr.evalString(vars, evalScope).trim().lowercase()
                    val numVal = inst.countExpr.evalDouble(vars, evalScope)
                    val isInfinite = strVal == "true" || strVal == "infinity" || strVal == "бесконечно" || (numVal != null && numVal <= 0.0)
                    val count = if (isInfinite) Int.MAX_VALUE else (numVal?.toInt() ?: 1)
                    val isFirstEntry = inst.loopId !in loopCounters
                    if (isFirstEntry) savedLoopVars[inst.loopId] = vars["i"]
                    val current = loopCounters.getOrPut(inst.loopId) { 0 }
                    if (current >= count) {
                        loopCounters.remove(inst.loopId)
                        val saved = savedLoopVars.remove(inst.loopId)
                        if (saved != null) vars["i"] = saved else vars.remove("i")
                        pc = inst.endPc
                    } else {
                        vars["i"] = current.toString()
                        pc++
                    }
                }

                is CompiledBlock.ForLoopEnd -> {
                    val cur = loopCounters[inst.loopId] ?: 0
                    loopCounters[inst.loopId] = cur + 1
                    pc = inst.startPc
                }

                is CompiledBlock.WhileLoopStart -> {
                    val cond = inst.condition.evaluate(vars, evalScope)
                    if (!cond) {
                        pc = inst.endPc
                    } else {
                        pc++
                    }
                }

                is CompiledBlock.WhileLoopEnd -> {
                    pc = inst.startPc
                }

                is CompiledBlock.WaitDelay -> {
                    val seconds = inst.secondsExpr.evalFloat(vars, evalScope, 1f).coerceIn(0.001f, 60f)
                    if (allowDelay) {
                        onUpdate?.invoke()
                        delay((seconds * 1000).toLong())
                        getLatestState?.invoke()?.let { live ->
                            deletedObjects.forEach { objects.remove(it) }
                            deletedJoysticks.forEach { joysticks.remove(it) }
                            live.objects.forEach { (name, liveObj) ->
                                if (name !in deletedObjects) {
                                    val currentObj = objects[name]
                                    if (currentObj != null) {
                                        val fields = modifiedFields[name] ?: emptySet()
                                        objects[name] = mergeAwaitedObject(currentObj, liveObj, fields)
                                    } else {
                                        objects[name] = liveObj
                                    }
                                }
                            }
                            live.joysticks.forEach { (name, liveJoy) ->
                                if (name !in deletedJoysticks && name !in joysticks) {
                                    joysticks[name] = liveJoy
                                }
                            }
                            if (live.camera != null) {
                                val currentCam = cameraRef[0]
                                if (currentCam != null) {
                                    cameraRef[0] = currentCam.copy(
                                        offsetX = live.camera.offsetX,
                                        offsetY = live.camera.offsetY
                                    )
                                } else {
                                    cameraRef[0] = live.camera
                                }
                            }
                        }
                    }
                    pc++
                }

                is CompiledBlock.WaitLoopStart -> {
                    val seconds = inst.secondsExpr.evalFloat(vars, evalScope, 1f).coerceIn(0.001f, 60f)
                    val count = inst.countExpr.evalDouble(vars, evalScope)?.toInt() ?: 1
                    val actualCount = if (count <= 0) Int.MAX_VALUE else count
                    val current = loopCounters.getOrPut(inst.loopId) { 0 }
                    if (current >= actualCount) {
                        loopCounters.remove(inst.loopId)
                        pc = if (inst.endPc >= 0) inst.endPc else instructions.size
                    } else {
                        if (allowDelay) {
                            onUpdate?.invoke()
                            delay((seconds * 1000).toLong())
                            getLatestState?.invoke()?.let { live ->
                                deletedObjects.forEach { objects.remove(it) }
                                deletedJoysticks.forEach { joysticks.remove(it) }
                                live.objects.forEach { (name, liveObj) ->
                                    if (name !in deletedObjects) {
                                        val currentObj = objects[name]
                                        if (currentObj != null) {
                                            val fields = modifiedFields[name] ?: emptySet()
                                            objects[name] = mergeAwaitedObject(currentObj, liveObj, fields)
                                        } else {
                                            objects[name] = liveObj
                                        }
                                    }
                                }
                                live.joysticks.forEach { (name, liveJoy) ->
                                    if (name !in deletedJoysticks && name !in joysticks) {
                                        joysticks[name] = liveJoy
                                    }
                                }
                                if (live.camera != null) {
                                    val currentCam = cameraRef[0]
                                    if (currentCam != null) {
                                        cameraRef[0] = currentCam.copy(
                                            offsetX = live.camera.offsetX,
                                            offsetY = live.camera.offsetY
                                        )
                                    } else {
                                        cameraRef[0] = live.camera
                                    }
                                }
                            }
                        }
                        pc++
                    }
                }

                is CompiledBlock.WaitLoopEnd -> {
                    val cur = loopCounters[inst.loopId] ?: 0
                    loopCounters[inst.loopId] = cur + 1
                    pc = inst.startPc
                }

                is CompiledBlock.WaitTimer -> {
                    val seconds = inst.secondsExpr.evalFloat(vars, evalScope, 1f).coerceIn(0.001f, 60f)
                    val count = inst.countExpr.evalDouble(vars, evalScope)?.toInt() ?: 1
                    val actualCount = if (count <= 0) Int.MAX_VALUE else count
                    if (allowDelay) {
                        repeat(actualCount) {
                            onUpdate?.invoke()
                            delay((seconds * 1000).toLong())
                            getLatestState?.invoke()?.let { live ->
                                deletedObjects.forEach { objects.remove(it) }
                                deletedJoysticks.forEach { joysticks.remove(it) }

                                live.objects.forEach { (name, liveObj) ->
                                    if (name !in deletedObjects) {
                                        val currentObj = objects[name]
                                        if (currentObj != null) {
                                            val fields = modifiedFields[name] ?: emptySet()
                                            objects[name] = mergeAwaitedObject(currentObj, liveObj, fields)
                                        } else {
                                            objects[name] = liveObj
                                        }
                                    }
                                }
                                live.joysticks.forEach { (name, liveJoy) ->
                                    if (name !in deletedJoysticks && name !in joysticks) {
                                        joysticks[name] = liveJoy
                                    }
                                }
                                if (live.camera != null) {
                                    val currentCam = cameraRef[0]
                                    if (currentCam != null) {
                                        cameraRef[0] = currentCam.copy(
                                            offsetX = live.camera.offsetX,
                                            offsetY = live.camera.offsetY
                                        )
                                    } else {
                                        cameraRef[0] = live.camera
                                    }
                                }
                            }
                            if (inst.innerBlocks.isNotEmpty()) {
                                val ok = executeCompiled(
                                    inst.innerBlocks, vars, objects, joysticks, tables, log, errors,
                                    allowDelay, physicsEnabledRef, setPhysicsEnabled, cameraRef, cameraModifiedRef, sceneSwitchRef,
                                    particles, particleEmitters, screenShakeRef, screenFlashRef, backgroundColorRef, clearFocusRef,
                                    returnValRef, callDepth,
                                    getLatestState, deletedObjects, deletedJoysticks, modifiedFields, evalScope, onUpdate
                                )
                                if (!ok) return false
                            }
                            onUpdate?.invoke()
                        }
                    }
                    pc++
                }

                is CompiledBlock.ReturnVal -> {
                    val ret = inst.valueExpr.evalString(vars, evalScope)
                    returnValRef[0] = ret
                    log += "  Возврат: \"$ret\""
                    onUpdate?.invoke()
                    return true
                }

                is CompiledBlock.CallFunc -> {
                    val funcName = inst.funcNameExpr.evalString(vars, evalScope).trim()
                    val funcScript = evalScope.functions[funcName]
                    if (funcScript == null) {
                        recordError("Функция «$funcName» не найдена в проекте")
                        pc++
                    } else if (callDepth >= 50) {
                        recordError("Превышен лимит рекурсии вызова функции «$funcName» (макс. 50)")
                        pc++
                    } else {
                        val argVals = inst.argsExpr.map { it.evalString(vars, evalScope) }
                        val paramNames = if (!funcScript.functionParams.isNullOrEmpty()) {
                            funcScript.functionParams
                        } else {
                            funcScript.eventTarget.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        }
                        val funcLocalVars = funcScript.localVars.orEmpty().associate { it.name to it.value }.toMutableMap()
                        val funcVars = (vars + funcLocalVars).toMutableMap()
                        paramNames.forEachIndexed { i, pName ->
                            if (i < argVals.size) {
                                funcVars[pName] = argVals[i]
                            }
                        }
                        log += "  Вызов «$funcName»(${argVals.joinToString(", ")})"
                        val funcRetRef = arrayOf<String?>(null)
                        runScript(
                            funcScript.blocks.mapNotNull { it.deserialize() }, funcVars, objects, joysticks, tables, log, errors,
                            allowDelay = false, physicsEnabledRef, setPhysicsEnabled, cameraRef, cameraModifiedRef, sceneSwitchRef,
                            particles, particleEmitters, screenShakeRef, screenFlashRef, backgroundColorRef, clearFocusRef,
                            returnValRef = funcRetRef, callDepth = callDepth + 1,
                            getLatestState = getLatestState, deletedObjects = deletedObjects, deletedJoysticks = deletedJoysticks,
                            modifiedFields = modifiedFields, evalScopeIn = evalScope, onUpdate = onUpdate
                        )
                        funcVars.forEach { (k, v) ->
                            if (k !in funcLocalVars.keys && k !in paramNames && !k.startsWith("collision_")) {
                                vars[k] = v
                            }
                        }
                        val resultVal = funcRetRef[0] ?: "0"
                        if (inst.returnVar.isNotBlank()) {
                            vars[inst.returnVar] = resultVal
                        }
                        // Переход на другую сцену внутри функции завершает и вызвавший скрипт,
                        // иначе переход терялся, а скрипт продолжал работать.
                        if (sceneSwitchRef[0] != null) return false
                        pc++
                    }
                }
                else -> {
                    // Инструкции без управления потоком — обработчики в Exec*.kt
                    val handled = ctx.execObjectOp(inst) || ctx.execPhysicsOp(inst) ||
                        ctx.execEffectOp(inst) || ctx.execDataOp(inst) || ctx.execSoundOp(inst)
                    if (!handled) recordError("Неизвестная инструкция: ${inst::class.simpleName}")
                    pc++
                }
            }
        }
        return true
    }

    fun parseColor(hex: String): Color = runCatching {
        val clean = hex.trim().trimStart('#')
        val long = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000 or long)
            8 -> Color(long)
            else -> Color(0xFF4F8EF7)
        }
    }.getOrDefault(Color(0xFF4F8EF7))

    /** Число для системной переменной: всегда с точкой, независимо от языка устройства (иначе «12,5» не разберётся). */
    private fun fmt1(v: Float): String = String.format(java.util.Locale.ROOT, "%.1f", v)

    fun parseHitboxPoints(s: String): List<Pair<Float, Float>> = runCatching {
        s.trim().split(";").mapNotNull { part ->
            val xy = part.trim().split(",")
            if (xy.size == 2) Pair(xy[0].trim().toFloat(), xy[1].trim().toFloat()) else null
        }
    }.getOrDefault(emptyList())

    fun serializeHitboxPoints(pts: List<Pair<Float, Float>>): String =
        pts.joinToString(";") { "${it.first},${it.second}" }
}
