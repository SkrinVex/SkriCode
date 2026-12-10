package su.SkrinVex.SkriCode.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import su.SkrinVex.SkriCode.block.*
import su.SkrinVex.SkriCode.data.deserialize
import su.SkrinVex.SkriCode.engine.ExprEval
import su.SkrinVex.SkriCode.ui.expr.ExpressionEditorScreen
import su.SkrinVex.SkriCode.ui.theme.*

data class ExprEditTarget(val blockIndex: Int, val paramKey: String, val paramLabel: String, val currentValue: String, val isIdentifier: Boolean = false, val branch: String? = null, val childIndex: Int = -1)

data class AnimEditorTarget(val blockIndex: Int, val block: BlockDef, val branch: String? = null, val childIndex: Int = -1)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(vm: EditorViewModel, onBack: () -> Unit, onLandscapeNeeded: (Boolean) -> Unit = {}) {
    val state by vm.state.collectAsState()
    val needsLandscape = state.orientation == su.SkrinVex.SkriCode.data.ProjectOrientation.LANDSCAPE
    var showPicker by remember { mutableStateOf(false) }
    var exprTarget by remember { mutableStateOf<ExprEditTarget?>(null) }
    var showScriptMenu by remember { mutableStateOf<String?>(null) }
    var showAddScriptDialog by remember { mutableStateOf(false) }
    var showScriptManager by remember { mutableStateOf(false) }
    var showBackpack by remember { mutableStateOf(false) }
    // Запрос имени при отправке чего-либо в рюкзак: (имя по умолчанию, что сделать после подтверждения)
    var backpackNameRequest by remember { mutableStateOf<Pair<String, (String) -> Unit>?>(null) }
    var positionPickerBlock by remember { mutableStateOf<Pair<Int, BlockDef>?>(null) }
    // blockIndex -> sim_hitbox block
    var hitboxEditorTarget by remember { mutableStateOf<Pair<Int, BlockDef>?>(null) }
    var animEditorTarget by remember { mutableStateOf<AnimEditorTarget?>(null) }
    var showLocationEditor by remember { mutableStateOf(false) }
    var blockToDelete by remember { mutableStateOf<BlockDef?>(null) }

    // Редактор локации — всегда портретная ориентация устройства, но рамка экрана по ориентации проекта
    if (showLocationEditor) {
        DisposableEffect(Unit) {
            onLandscapeNeeded(false)
            onDispose { onLandscapeNeeded(false) }
        }
        val projectIsLandscape = state.orientation == su.SkrinVex.SkriCode.data.ProjectOrientation.LANDSCAPE
        val uiBlocks = state.allScriptBlocks.filter { it.params.containsKey("x") && it.params.containsKey("y") }
        LocationEditorScreen(
            projectId = state.projectId,
            uiBlocks = uiBlocks,
            initialBlocks = state.locationBlocks,
            scenes = state.scenes,
            currentSceneId = state.activeSceneId,
            spriteNames = state.spriteNames,
            sprites = state.sprites,
            isLandscape = projectIsLandscape,
            onCopyToScene = { block, sceneId -> vm.copyLocationBlockToScene(block, sceneId) },
            onSendObjectToBackpack = { block, name -> vm.sendObjectToBackpack(block, name) },
            onRegisterSprite = { asset -> vm.registerSpriteAsset(asset) },
            onSave = { blocks ->
                vm.updateLocationBlocks(blocks)
                showLocationEditor = false
            },
            onDismiss = { showLocationEditor = false }
        )
        return
    }

    // Рюкзак — вставка скриптов/блоков в текущий проект
    if (showBackpack) {
        su.SkrinVex.SkriCode.ui.backpack.BackpackScreen(
            onBack = { showBackpack = false },
            onPasteScript = vm::pasteScriptFromBackpack,
            onPasteBlock = vm::pasteBlockFromBackpack,
            onPasteScene = vm::pasteSceneFromBackpack,
            onPasted = { showBackpack = false }
        )
        return
    }

    // Редактор хитбоксов — полноэкранный
    hitboxEditorTarget?.let { (blockIndex, block) ->
        val objName = block.params["name"]?.value ?: ""
        val simObj = state.activeBlocks.find {
            (it.type == "sim_create" || it.type == "sim_text" || it.type == "sim_sprite") && it.params["name"]?.value == objName
        }
        val fakeObj = simObj?.let {
            val spriteName = it.params["sprite"]?.value?.ifBlank { null }
            val spriteAsset = if (spriteName != null) state.sprites.find { s -> s.name == spriteName } else null
            val rawW = it.params["width"]?.value?.toFloatOrNull() ?: 0f
            val rawH = it.params["height"]?.value?.toFloatOrNull() ?: 0f
            val w = if (rawW > 0f) rawW else (spriteAsset?.width?.toFloat() ?: 100f)
            val h = if (rawH > 0f) rawH else (spriteAsset?.height?.toFloat() ?: 60f)
            su.SkrinVex.SkriCode.engine.SimObject(
                name = objName, x = 0f, y = 0f,
                width = w, height = h,
                radius = it.params["radius"]?.value?.toFloatOrNull() ?: 0f,
                color = su.SkrinVex.SkriCode.engine.SimEngine.parseColor(it.params["color"]?.value ?: "#4F8EF7"),
                spriteName = spriteName
            )
        } ?: su.SkrinVex.SkriCode.engine.SimObject(
            name = objName, x = 0f, y = 0f, width = 100f, height = 60f, radius = 8f,
            color = androidx.compose.ui.graphics.Color(0xFF4F8EF7)
        )
        val existingPoints = su.SkrinVex.SkriCode.engine.SimEngine.parseHitboxPoints(
            block.params["points"]?.value ?: ""
        )
        HitboxEditorScreen(
            obj = fakeObj,
            initialPoints = existingPoints,
            projectId = state.projectId,
            spriteName = fakeObj.spriteName,
            onConfirm = { pts ->
                val serialized = su.SkrinVex.SkriCode.engine.SimEngine.serializeHitboxPoints(pts)
                vm.updateParam(blockIndex, "type", if (pts.isEmpty()) "auto" else "manual")
                vm.updateParam(blockIndex, "points", serialized)
                hitboxEditorTarget = null
            },
            onDismiss = { hitboxEditorTarget = null }
        )
        return
    }

    // Редактор анимации спрайт-листов — полноэкранный
    animEditorTarget?.let { target ->
        val b = target.block
        val sprite = b.params["sprite"]?.value ?: ""
        val cols = b.params["cols"]?.value?.toIntOrNull() ?: 4
        val rows = b.params["rows"]?.value?.toIntOrNull() ?: 1
        val start = b.params["startFrame"]?.value?.toIntOrNull() ?: 0
        val end = b.params["endFrame"]?.value?.toIntOrNull() ?: 0
        val fps = b.params["fps"]?.value?.toFloatOrNull() ?: 12f
        val loop = b.params["loop"]?.value != "false"
        val offX = b.params["offsetX"]?.value?.toIntOrNull() ?: 0
        val offY = b.params["offsetY"]?.value?.toIntOrNull() ?: 0
        val spX = b.params["spacingX"]?.value?.toIntOrNull() ?: 0
        val spY = b.params["spacingY"]?.value?.toIntOrNull() ?: 0
        val fw = b.params["frameW"]?.value?.toIntOrNull() ?: 0
        val fh = b.params["frameH"]?.value?.toIntOrNull() ?: 0

        SpriteAnimationEditorScreen(
            initialSprite = sprite,
            initialCols = cols,
            initialRows = rows,
            initialStartFrame = start,
            initialEndFrame = end,
            initialFps = fps,
            initialLoop = loop,
            initialOffsetX = offX,
            initialOffsetY = offY,
            initialSpacingX = spX,
            initialSpacingY = spY,
            initialFrameW = fw,
            initialFrameH = fh,
            sprites = state.sprites,
            projectId = state.projectId,
            onConfirm = { sName, nCols, nRows, nStart, nEnd, nFps, nLoop, nOffX, nOffY, nSpX, nSpY, nFw, nFh ->
                fun setP(key: String, value: String) {
                    if (target.branch != null && target.childIndex >= 0) {
                        vm.updateChildParam(target.blockIndex, target.branch, target.childIndex, key, value)
                    } else {
                        vm.updateParam(target.blockIndex, key, value)
                    }
                }
                setP("sprite", sName)
                setP("cols", nCols.toString())
                setP("rows", nRows.toString())
                setP("startFrame", nStart.toString())
                setP("endFrame", nEnd.toString())
                setP("fps", nFps.toInt().toString())
                setP("loop", nLoop.toString())
                setP("offsetX", nOffX.toString())
                setP("offsetY", nOffY.toString())
                setP("spacingX", nSpX.toString())
                setP("spacingY", nSpY.toString())
                setP("frameW", nFw.toString())
                setP("frameH", nFh.toString())
                animEditorTarget = null
            },
            onDismiss = { animEditorTarget = null }
        )
        return
    }

    // Редактор выражений — полноэкранный
    exprTarget?.let { target ->
        ExpressionEditorScreen(
            initialValue = target.currentValue,
            paramLabel = target.paramLabel,
            variables = state.visibleVars,
            tags = state.visibleTags,
            tables = state.visibleTables,
            functions = state.customFunctions,
            functionParams = state.activeFunctionParams,
            isIdentifier = target.isIdentifier,
            onConfirm = { value ->
                if (target.branch != null && target.childIndex >= 0) {
                    vm.updateChildParam(target.blockIndex, target.branch, target.childIndex, target.paramKey, value)
                } else {
                    vm.updateParam(target.blockIndex, target.paramKey, value)
                }
                exprTarget = null
            },
            onCreateVar = { name, scope -> vm.addVariable(name, scope) },
            onDeleteVar = { name, scope -> vm.deleteVariable(name, scope) },
            onCreateTag = { name, scope -> vm.addTag(name, scope) },
            onDeleteTag = { name, scope -> vm.deleteTag(name, scope) },
            onCreateTable = { name, scope -> vm.addTable(name, scope) },
            onDeleteTable = { name, scope -> vm.deleteTable(name, scope) },
            onSetTableEntry = { name, scope, k, v -> vm.setTableEntry(name, scope, k, v) },
            onRemoveTableEntry = { name, scope, k -> vm.removeTableEntry(name, scope, k) },
            onBack = { exprTarget = null }
        )
        return
    }

    // Визуальный позиционировщик — полноэкранный
    positionPickerBlock?.let { (blockIndex, block) ->
        DisposableEffect(Unit) {
            onLandscapeNeeded(needsLandscape)
            onDispose { onLandscapeNeeded(false) }
        }
        val vars = emptyMap<String, String>()
        fun evalF(key: String, default: Float): Float {
            val raw = block.params[key]?.value ?: return default
            return ExprEval.eval(raw, vars).value.toFloatOrNull() ?: default
        }
        val allOtherBlocks = if (ThemeManager.showObjectsInPicker) {
            val scriptBlocks = state.allScriptBlocks.filter { it.id != block.id && it.params.containsKey("x") && it.params.containsKey("y") }
            val locBlocks = state.locationBlocks.mapNotNull { it.deserialize() }.filter { it.id != block.id }
            scriptBlocks + locBlocks
        } else emptyList()
        
        PositionPickerScreen(
            projectId = state.projectId,
            objectName = block.params["name"]?.value ?: block.displayName,
            blockType = block.type,
            objectWidth = if (block.type == "sim_joystick") evalF("baseRadius", 100f).coerceAtLeast(10f) * 2f
                          else evalF("width", 100f).coerceAtLeast(10f),
            objectHeight = if (block.type == "sim_joystick") evalF("baseRadius", 100f).coerceAtLeast(10f) * 2f
                           else evalF("height", 60f).coerceAtLeast(10f),
            objectRadius = evalF("radius", 8f).coerceAtLeast(0f),
            objectColor = block.params["color"]?.value?.let {
                runCatching {
                    val c = it.trim().trimStart('#').toLong(16)
                    if (it.trim().trimStart('#').length == 6) androidx.compose.ui.graphics.Color(0xFF000000 or c)
                    else androidx.compose.ui.graphics.Color(c)
                }.getOrNull()
            } ?: block.params["baseColor"]?.value?.let {
                runCatching {
                    val c = it.trim().trimStart('#').toLong(16)
                    androidx.compose.ui.graphics.Color(0xFF000000 or c)
                }.getOrNull()
            } ?: androidx.compose.ui.graphics.Color(0xFF4F8EF7),
            objectSprite = block.params["sprite"]?.value?.ifBlank { null }
                ?: block.children["setup"]?.firstOrNull { it.type == "set_texture" }?.params?.get("sprite")?.value?.ifBlank { null },
            sprites = state.sprites,
            initialX = evalF("x", 0f),
            initialY = evalF("y", 0f),
            showOtherObjects = ThemeManager.showObjectsInPicker,
            otherBlocks = allOtherBlocks,
            onConfirm = { xExpr, yExpr ->
                vm.updateParam(blockIndex, "x", xExpr)
                vm.updateParam(blockIndex, "y", yExpr)
                positionPickerBlock = null
            },
            onDismiss = { positionPickerBlock = null }
        )
        return
    }

    // Диалог ошибок
    if (state.validationErrors.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = vm::dismissErrors,
            containerColor = Surface2,
            icon = { Icon(Icons.Default.Warning, null, tint = Warning) },
            title = { Text("Исправь ошибки", color = TextPrim) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.validationErrors.forEach { err ->
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.ErrorOutline, null, tint = Danger,
                                modifier = Modifier.size(16.dp).padding(top = 2.dp))
                            Text(err, color = TextPrim, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = vm::dismissErrors,
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                    Text("Понял", color = Navy900)
                }
            }
        )
    }

    Box(Modifier.fillMaxSize().background(Navy900)) {
        Column(Modifier.fillMaxSize()) {
            // TopBar
            Surface(color = Surface1, shadowElevation = 4.dp) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = TextPrim)
                        }
                        Text(state.projectName, color = TextPrim, fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp, modifier = Modifier.weight(1f).padding(horizontal = 4.dp), maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        val canUndo by vm.canUndo.collectAsState()
                        val canRedo by vm.canRedo.collectAsState()
                        IconButton(onClick = vm::undo, enabled = canUndo) {
                            Icon(Icons.AutoMirrored.Filled.Undo, "Отменить",
                                tint = if (canUndo) TextPrim else TextSec.copy(alpha = 0.35f))
                        }
                        IconButton(onClick = vm::redo, enabled = canRedo) {
                            Icon(Icons.AutoMirrored.Filled.Redo, "Повторить",
                                tint = if (canRedo) TextPrim else TextSec.copy(alpha = 0.35f))
                        }
                        var showSimSettings by remember { mutableStateOf(false) }
                        var showProjectSettings by remember { mutableStateOf(false) }
                        var showMoreMenu by remember { mutableStateOf(false) }
                        if (showSimSettings) {
                            SimSettingsDialog(onDismiss = { showSimSettings = false })
                        }
                        if (showProjectSettings) {
                            ProjectSettingsDialog(
                                orientation = state.orientation,
                                onOrientationChange = { vm.setOrientation(it) },
                                packageName = state.packageName,
                                onPackageNameChange = { vm.setPackageName(it) },
                                onDismiss = { showProjectSettings = false },
                                vm = vm,
                                projectName = state.projectName
                            )
                        }
                        IconButton(onClick = { showLocationEditor = true }) {
                            Icon(Icons.Default.Map, "Редактор локации", tint = TextSec)
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(Icons.Default.MoreVert, "Ещё", tint = TextSec)
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                containerColor = Surface2
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Рюкзак", color = TextPrim) },
                                    leadingIcon = { Icon(Icons.Default.Backpack, null, tint = TextSec) },
                                    onClick = { showMoreMenu = false; showBackpack = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Настройки проекта", color = TextPrim) },
                                    leadingIcon = { Icon(Icons.Default.Tune, null, tint = TextSec) },
                                    onClick = { showMoreMenu = false; showProjectSettings = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Настройки симуляции", color = TextPrim) },
                                    leadingIcon = { Icon(Icons.Default.Settings, null, tint = TextSec) },
                                    onClick = { showMoreMenu = false; showSimSettings = true }
                                )
                            }
                        }
                        IconButton(onClick = vm::runSim) {
                            Icon(Icons.Default.PlayArrow, "Запустить", tint = Success)
                        }
                    }
                    // Панель сцен
                    SceneTabsRow(
                        scenes = state.scenes,
                        activeId = state.activeScene.id,
                        onSelect = vm::selectScene,
                        onAdd = { vm.addScene("Сцена ${state.scenes.size + 1}") },
                        onRename = { id, name -> vm.renameScene(id, name) },
                        onDelete = { id -> vm.deleteScene(id) },
                        onMove = { from, to -> vm.moveScene(from, to) },
                        onSendToBackpack = { scene ->
                            // Для активной сцены живые правки лежат в state.scripts/state.locationBlocks,
                            // а не в scene — берём их, чтобы в рюкзак не улетела устаревшая копия.
                            val liveScene = if (scene.id == state.activeSceneId)
                                scene.copy(scripts = state.scripts, locationBlocks = state.locationBlocks)
                            else scene
                            backpackNameRequest = liveScene.name to { name -> vm.sendSceneToBackpack(liveScene, name) }
                        }
                    )
                    // Панель скриптов
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        ScriptTabsRow(
                            scripts = state.scripts,
                            activeId = state.activeScript.id,
                            onSelect = vm::selectScript,
                            onAdd = { showAddScriptDialog = true },
                            onLongPress = { showScriptMenu = it },
                            modifier = Modifier.weight(1f)
                        )
                        if (state.scripts.size > 3) {
                            IconButton(onClick = { showScriptManager = true }) {
                                Icon(Icons.Default.List, "Все скрипты", tint = TextSec, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            // Блоки активного скрипта
            val activeBlocks = state.activeBlocks
            val activeScriptId = state.activeScript.id
            val listState = rememberLazyListState()

            // Восстанавливаем позицию при смене скрипта
            LaunchedEffect(activeScriptId) {
                val pos = vm.getScrollPosition(activeScriptId)
                if (pos > 0) listState.scrollToItem(pos)
            }

            // Сохраняем позицию при уходе со скрипта (не при каждом пикселе)
            DisposableEffect(activeScriptId) {
                onDispose { vm.saveScrollPosition(activeScriptId, listState.firstVisibleItemIndex) }
            }

            // Локальное состояние свёрнутости — инициализируем из ViewModel при смене скрипта
            val collapsedState = remember(activeScriptId) {
                mutableStateMapOf<String, Boolean>().also { map ->
                    activeBlocks.forEach { block ->
                        val c = vm.isBlockCollapsed(activeScriptId, block.id)
                        android.util.Log.d("SkriCode", "collapsedState init block=${block.id} type=${block.type} collapsed=$c")
                        if (c) map[block.id] = true
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Заголовок события скрипта
                item {
                    ScriptEventHeader(
                        script = state.activeScript,
                        variables = state.visibleVars,
                        tags = state.visibleTags,
                        onChangeEvent = { event, target -> vm.setScriptEvent(state.activeScript.id, event, target) }
                    )
                }
                if (activeBlocks.isEmpty()) {
                    item { EmptyState() }
                }
                itemsIndexed(activeBlocks, key = { _, b -> b.id }) { index, block ->
                    val collapsed = collapsedState[block.id] ?: vm.isBlockCollapsed(activeScriptId, block.id)

                    val openTypes = setOf("if_open", "for_loop_open", "while_loop_open", "wait_open")
                    val closeTypes = setOf("if_close", "for_loop_close", "while_loop_close", "wait_close")
                    val isOpenCloseElse = block.type in openTypes || block.type in closeTypes || block.type == "else_block"

                    // Определяем скрыт ли блок из-за свёрнутого open или else
                    val isBodyHidden = run {
                        if (block.type in openTypes) return@run false
                        val pairId = block.pairId
                        if (pairId.isBlank()) return@run false

                        val openIdx = activeBlocks.indexOfFirst { it.pairId == pairId && it.type in openTypes }
                        val elseIdx = activeBlocks.indexOfFirst { it.pairId == pairId && it.type == "else_block" }
                        val closeIdx = activeBlocks.indexOfFirst { it.pairId == pairId && it.type in closeTypes }

                        val openCollapsed = if (openIdx >= 0) {
                            val id = activeBlocks[openIdx].id
                            collapsedState[id] ?: vm.isBlockCollapsed(activeScriptId, id)
                        } else false

                        val elseCollapsed = if (elseIdx >= 0) {
                            val id = activeBlocks[elseIdx].id
                            collapsedState[id] ?: vm.isBlockCollapsed(activeScriptId, id)
                        } else false

                        when {
                            block.type == "else_block" -> false
                            block.type in closeTypes -> if (elseIdx < 0) openCollapsed else elseCollapsed
                            elseIdx >= 0 && index > elseIdx && (closeIdx < 0 || index < closeIdx) -> elseCollapsed
                            openIdx >= 0 && index > openIdx && (elseIdx < 0 || index < elseIdx) -> openCollapsed
                            else -> false
                        }
                    }
                    if (isBodyHidden) return@itemsIndexed

                    // Отступ: open/close/else — всегда 0, тело внутри пары — глубина * 12dp
                    val indentDp = if (isOpenCloseElse) 0.dp else remember(activeBlocks, index) {
                        var depth = 0
                        for (i in 0 until index) {
                            val t = activeBlocks[i].type
                            if (t in openTypes) {
                                val pairId = activeBlocks[i].pairId
                                val closeIdx = if (pairId.isNotBlank())
                                    activeBlocks.indexOfFirst { it.pairId == pairId && it.type in closeTypes }
                                else activeBlocks.indexOfFirst { it.type in closeTypes }
                                if (closeIdx < 0 || closeIdx >= index) depth++
                            } else if (t in closeTypes && depth > 0) depth--
                        }
                        depth
                    }.let { (it * 12).dp }

                    BlockCard(
                        block = block,
                        index = index,
                        total = activeBlocks.size,
                        variables = state.visibleVars,
                        allBlocks = state.allScriptBlocks,
                        customFunctions = state.customFunctions,
                        sceneNames = state.sceneNames,
                        spriteNames = state.spriteNames,
                        soundNames = state.soundNames,
                        collapsed = collapsed,
                        scriptId = activeScriptId,
                        onToggleCollapse = {
                            val next = vm.toggleBlockCollapsed(activeScriptId, block.id)
                            collapsedState[block.id] = next
                        },
                        onToggleChildCollapsed = { childId -> vm.toggleBlockCollapsed(activeScriptId, childId) },
                        isChildCollapsed = { childId -> vm.isBlockCollapsed(activeScriptId, childId) },
                        onRemove = { blockToDelete = block },
                        onToggleEnabled = { vm.toggleBlockEnabled(block.id) },
                        onMoveUp = { if (vm.canMoveUp(index, activeBlocks)) vm.moveBlock(index, index - 1) },
                        onMoveDown = { if (vm.canMoveDown(index, activeBlocks)) vm.moveBlock(index, index + 1) },
                        canMoveUp = vm.canMoveUp(index, activeBlocks),
                        canMoveDown = vm.canMoveDown(index, activeBlocks),
                        onMoveTo = { targetIndex -> vm.moveBlock(index, targetIndex) },
                        onDuplicate = { vm.duplicateBlock(index) },
                        onParamChange = { k, v -> vm.updateParam(index, k, v) },
                        onCopyBlock = { vm.copyBlock(index) },
                        onSendToBackpack = { backpackNameRequest = block.displayName to { name -> vm.sendBlockToBackpack(index, name) } },
                        onOpenExpr = { key, label, cur, isId -> exprTarget = ExprEditTarget(index, key, label, cur, isId) },
                        onOpenPositionPicker = { b -> positionPickerBlock = index to b },
                        onOpenHitboxEditor = { b -> hitboxEditorTarget = index to b },
                        onOpenAnimEditor = { b -> animEditorTarget = AnimEditorTarget(index, b) },
                        onAddChild = { branch, type -> vm.addChildBlock(index, branch, type) },
                        onRemoveChild = { branch, ci -> vm.removeChildBlock(index, branch, ci) },
                        onChildParamChange = { branch, ci, k, v -> vm.updateChildParam(index, branch, ci, k, v) },
                        onOpenChildExpr = { branch, ci, key, label, cur, isId -> exprTarget = ExprEditTarget(index, key, label, cur, isId, branch, ci) },
                        onOpenChildPositionPicker = { branch, ci, b ->
                            val childBlock = state.activeScript.blocks[index].deserialize()
                                ?.children?.get(branch)?.getOrNull(ci) ?: b
                            positionPickerBlock = index to childBlock
                        },
                        onOpenChildAnimEditor = { branch, ci, b ->
                            val childBlock = state.activeScript.blocks[index].deserialize()
                                ?.children?.get(branch)?.getOrNull(ci) ?: b
                            animEditorTarget = AnimEditorTarget(index, childBlock, branch, ci)
                        },
                        onUpdateChild = { branch, ci, updated -> vm.replaceChildBlock(index, branch, ci, updated) },
                        indentStart = indentDp
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showPicker = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            containerColor = Accent
        ) {
            Icon(Icons.Default.Add, "Добавить блок", tint = Navy900)
        }
    }

    // Диалог подтверждения удаления блока
    if (blockToDelete != null) {
        val b = blockToDelete!!
        val isPaired = b.pairId.isNotBlank()
        AlertDialog(
            onDismissRequest = { blockToDelete = null },
            containerColor = Surface2,
            icon = { Icon(Icons.Default.DeleteOutline, null, tint = Danger) },
            title = { Text("Удалить блок?", color = TextPrim) },
            text = { Text(
                if (isPaired) "«${b.displayName}» и все связанные блоки (включая тело) будут удалены."
                else "«${b.displayName}»${if (b.children.isNotEmpty()) " и все вложенные блоки" else ""} будут удалены.",
                color = TextSec
            ) },
            confirmButton = {
                Button(
                    onClick = {
                        vm.removeBlock(b.id)
                        blockToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Danger)
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = { TextButton(onClick = { blockToDelete = null }) { Text("Отмена", color = TextSec) } }
        )
    }

    // Диалог добавления скрипта
    if (showAddScriptDialog) {
        var scriptName by remember { mutableStateOf("Скрипт ${state.scripts.size + 1}") }
        AlertDialog(
            onDismissRequest = { showAddScriptDialog = false },
            containerColor = Surface2,
            title = { Text("Новый скрипт", color = TextPrim) },
            text = {
                OutlinedTextField(
                    value = scriptName, onValueChange = { scriptName = it },
                    label = { Text("Название") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent, focusedLabelColor = Accent,
                        cursorColor = Accent, focusedTextColor = TextPrim, unfocusedTextColor = TextPrim
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = { if (scriptName.isNotBlank()) { vm.addScript(scriptName.trim()); showAddScriptDialog = false } },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) { Text("Создать", color = Navy900) }
            },
            dismissButton = { TextButton(onClick = { showAddScriptDialog = false }) { Text("Отмена", color = TextSec) } }
        )
    }

    // Меню скрипта (долгое нажатие) — переименовать / удалить
    showScriptMenu?.let { scriptId ->
        val script = state.scripts.find { it.id == scriptId }
        if (script != null) {
            ScriptMenuDialog(
                script = script,
                onRename = { name -> vm.renameScript(scriptId, name); showScriptMenu = null },
                onDelete = { vm.deleteScript(scriptId); showScriptMenu = null },
                onCopy = { vm.copyScript(script) },
                onSendToBackpack = { backpackNameRequest = script.name to { name -> vm.sendScriptToBackpack(script, name) } },
                onDismiss = { showScriptMenu = null }
            )
        }
    }

    // Менеджер скриптов — поиск + список всех событий/функций с быстрым редактированием
    if (showScriptManager) {
        ScriptManagerSheet(
            scripts = state.scripts,
            activeId = state.activeScript.id,
            onSelect = { id -> vm.selectScript(id); showScriptManager = false },
            onRename = vm::renameScript,
            onDelete = vm::deleteScript,
            onCopy = vm::copyScript,
            onSendToBackpack = { script -> backpackNameRequest = script.name to { name -> vm.sendScriptToBackpack(script, name) } },
            onAdd = { showScriptManager = false; showAddScriptDialog = true },
            onDismiss = { showScriptManager = false }
        )
    }

    // Запрос имени при отправке в рюкзак (скрипт/блок/сцена)
    backpackNameRequest?.let { (defaultName, onConfirm) ->
        su.SkrinVex.SkriCode.ui.backpack.BackpackNameDialog(
            defaultName = defaultName,
            onConfirm = { name -> onConfirm(name); backpackNameRequest = null },
            onDismiss = { backpackNameRequest = null }
        )
    }

    // FAB вставки — показывается когда в буфере есть скрипт или блок
    if (state.clipboardIsScript != null) {
        Box(Modifier.fillMaxSize()) {
            ExtendedFloatingActionButton(
                onClick = { if (state.clipboardIsScript == true) vm.pasteScript() else vm.pasteBlock() },
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 20.dp),
                containerColor = Color(0xFF2A2F3E),
                contentColor = Accent,
                icon = { Icon(Icons.Default.ContentPaste, null) },
                text = { Text(if (state.clipboardIsScript == true) "Вставить скрипт" else "Вставить блок") }
            )
        }
    }

    if (showPicker) {
        BlockPickerSheet(onDismiss = { showPicker = false }, onPick = { type -> vm.addBlock(type); showPicker = false })
    }
}

@Composable
internal fun EmptyState() {
    Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.ViewModule, null, tint = TextSec, modifier = Modifier.size(48.dp))
            Text("Нет блоков", color = TextPrim, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            Text("Нажми + чтобы добавить блок", color = TextSec, fontSize = 13.sp)
        }
    }
}
