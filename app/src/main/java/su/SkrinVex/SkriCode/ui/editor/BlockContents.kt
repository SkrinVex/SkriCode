package su.SkrinVex.SkriCode.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import su.SkrinVex.SkriCode.block.*
import su.SkrinVex.SkriCode.data.ProjectVar
import su.SkrinVex.SkriCode.data.Script
import su.SkrinVex.SkriCode.ui.theme.*

@Composable
internal fun IfBlockContent(
    block: BlockDef,
    variables: List<ProjectVar>,
    allBlocks: List<BlockDef> = emptyList(),
    customFunctions: List<Script> = emptyList(),
    sceneNames: List<String> = emptyList(),
    spriteNames: List<String> = emptyList(),
    soundNames: List<String> = emptyList(),
    scriptId: String = "",
    onToggleChildCollapsed: ((blockId: String) -> Boolean)? = null,
    isChildCollapsed: ((blockId: String) -> Boolean)? = null,
    onParamChange: (String, String) -> Unit,
    onOpenExpr: (key: String, label: String, current: String, isIdentifier: Boolean) -> Unit,
    onAddChild: (branch: String, type: String) -> Unit,
    onRemoveChild: (branch: String, childIndex: Int) -> Unit,
    onChildParamChange: (branch: String, childIndex: Int, key: String, value: String) -> Unit,
    onOpenChildExpr: (branch: String, childIndex: Int, key: String, label: String, current: String, isIdentifier: Boolean) -> Unit,
    onOpenChildPositionPicker: ((branch: String, childIndex: Int, block: BlockDef) -> Unit)? = null,
    onOpenChildAnimEditor: ((branch: String, childIndex: Int, block: BlockDef) -> Unit)? = null,
    onUpdateChild: ((branch: String, childIndex: Int, updated: BlockDef) -> Unit)? = null
) {

    // Левое значение
    val ops = listOf("==", "!=", ">", "<", ">=", "<=")
    val opLabels = mapOf("==" to "равно", "!=" to "≠", ">" to "больше", "<" to "меньше", ">=" to "≥", "<=" to "≤")

    val leftParam = block.params["left"]!!
    ExprChip(param = leftParam, variables = variables,
        onClick = { onOpenExpr("left", leftParam.label, leftParam.value, false) })
    Spacer(Modifier.height(6.dp))

    // Оператор
    val currentOp = block.params["op"]?.value ?: "=="
    Column {
        Text("Оператор", color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ops.forEach { op ->
                val active = currentOp == op
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) Warning.copy(0.2f) else Surface3)
                        .border(1.dp, if (active) Warning else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { onParamChange("op", op) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(op, color = if (active) Warning else TextPrim, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Text(opLabels[op] ?: "", color = if (active) Warning.copy(0.8f) else TextSec, fontSize = 9.sp)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(6.dp))

    // Правое значение
    val rightParam = block.params["right"]!!
    ExprChip(param = rightParam, variables = variables,
        onClick = { onOpenExpr("right", rightParam.label, rightParam.value, false) })
    Spacer(Modifier.height(10.dp))

    // Ветки
    IfBranchSection(
        label = "Если истина",
        color = Color(0xFF4ADE80),
        branch = "then",
        blocks = block.children["then"] ?: emptyList(),
        variables = variables,
        customFunctions = customFunctions,
        scriptId = scriptId,
        onToggleChildCollapsed = onToggleChildCollapsed,
        isChildCollapsed = isChildCollapsed,
        onAddChild = onAddChild, onRemoveChild = onRemoveChild,
        onChildParamChange = onChildParamChange, onOpenChildExpr = onOpenChildExpr,
        onOpenChildPositionPicker = onOpenChildPositionPicker,
        onOpenChildAnimEditor = onOpenChildAnimEditor,
        onUpdateChild = if (onUpdateChild != null) {{ ci, upd -> onUpdateChild("then", ci, upd) }} else null,
        allBlocks = allBlocks, sceneNames = sceneNames, spriteNames = spriteNames, soundNames = soundNames
    )
    Spacer(Modifier.height(6.dp))
    IfBranchSection(
        label = "Если ложь",
        color = TextSec,
        branch = "else",
        blocks = block.children["else"] ?: emptyList(),
        variables = variables,
        customFunctions = customFunctions,
        scriptId = scriptId,
        onToggleChildCollapsed = onToggleChildCollapsed,
        isChildCollapsed = isChildCollapsed,
        onAddChild = onAddChild, onRemoveChild = onRemoveChild,
        onChildParamChange = onChildParamChange, onOpenChildExpr = onOpenChildExpr,
        onOpenChildPositionPicker = onOpenChildPositionPicker,
        onOpenChildAnimEditor = onOpenChildAnimEditor,
        onUpdateChild = if (onUpdateChild != null) {{ ci, upd -> onUpdateChild("else", ci, upd) }} else null,
        allBlocks = allBlocks, sceneNames = sceneNames, spriteNames = spriteNames, soundNames = soundNames
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IfBranchSection(
    label: String,
    color: Color,
    branch: String,
    blocks: List<BlockDef>,
    variables: List<ProjectVar>,
    customFunctions: List<Script> = emptyList(),
    scriptId: String = "",
    onToggleChildCollapsed: ((blockId: String) -> Boolean)? = null,
    isChildCollapsed: ((blockId: String) -> Boolean)? = null,
    onAddChild: (branch: String, type: String) -> Unit,
    onRemoveChild: (branch: String, childIndex: Int) -> Unit,
    onChildParamChange: (branch: String, childIndex: Int, key: String, value: String) -> Unit,
    onOpenChildExpr: (branch: String, childIndex: Int, key: String, label: String, current: String, isIdentifier: Boolean) -> Unit,
    onOpenChildPositionPicker: ((branch: String, childIndex: Int, block: BlockDef) -> Unit)? = null,
    onOpenChildAnimEditor: ((branch: String, childIndex: Int, block: BlockDef) -> Unit)? = null,
    onUpdateChild: ((childIndex: Int, updated: BlockDef) -> Unit)? = null,
    allBlocks: List<BlockDef> = emptyList(),
    sceneNames: List<String> = emptyList(),
    spriteNames: List<String> = emptyList(),
    soundNames: List<String> = emptyList()
) {
    var showPicker by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .background(Surface3)
            .border(1.dp, color.copy(0.35f), RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).height(14.dp).clip(RoundedCornerShape(2.dp)).background(color))
            Spacer(Modifier.width(8.dp))
            Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            IconButton(onClick = { showPicker = true }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Add, "Добавить блок", tint = TextSec, modifier = Modifier.size(16.dp))
            }
        }
        if (blocks.isEmpty()) {
            Text("Нет блоков — нажми +", color = TextSec.copy(0.5f), fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp, start = 11.dp))
        } else {
            Spacer(Modifier.height(6.dp))
            blocks.forEachIndexed { ci, child ->
                val collapsedState = remember(scriptId, child.id) { mutableStateOf(isChildCollapsed?.invoke(child.id) ?: false) }
                ChildBlockRow(
                    block = child, childIndex = ci, branch = branch,
                    variables = variables,
                    allBlocks = allBlocks,
                    customFunctions = customFunctions,
                    sceneNames = sceneNames,
                    spriteNames = spriteNames,
                    soundNames = soundNames,
                    accentColor = color,
                    collapsed = collapsedState.value,
                    onToggleCollapse = {
                        val next = onToggleChildCollapsed?.invoke(child.id) ?: !collapsedState.value
                        collapsedState.value = next
                    },
                    onRemove = { onRemoveChild(branch, ci) },
                    onParamChange = { k, v -> onChildParamChange(branch, ci, k, v) },
                    onOpenExpr = { k, lbl, cur, isId -> onOpenChildExpr(branch, ci, k, lbl, cur, isId) },
                    onOpenPositionPicker = if (onOpenChildPositionPicker != null) {{ onOpenChildPositionPicker(branch, ci, child) }} else null,
                    onOpenAnimEditor = if (onOpenChildAnimEditor != null) {{ onOpenChildAnimEditor(branch, ci, child) }} else null,
                    onAddGrandchild = { childBranch, type ->
                        val newBlock = BlockRegistry.create(type) ?: return@ChildBlockRow
                        val newChildren = child.children.toMutableMap()
                        newChildren[childBranch] = (newChildren[childBranch] ?: emptyList()) + newBlock
                        onUpdateChild?.invoke(ci, child.copy(children = newChildren))
                    },
                    onRemoveGrandchild = { childBranch, gci ->
                        val newChildren = child.children.toMutableMap()
                        newChildren[childBranch] = (newChildren[childBranch] ?: emptyList()).toMutableList().also { it.removeAt(gci) }
                        onUpdateChild?.invoke(ci, child.copy(children = newChildren))
                    },
                    onGrandchildParamChange = { childBranch, gci, k, v ->
                        val grandchildren = (child.children[childBranch] ?: emptyList()).toMutableList()
                        if (gci < grandchildren.size) {
                            grandchildren[gci] = grandchildren[gci].withParam(k, v)
                            val newChildren = child.children.toMutableMap()
                            newChildren[childBranch] = grandchildren
                            onUpdateChild?.invoke(ci, child.copy(children = newChildren))
                        }
                    },
                    onOpenGrandchildExpr = { childBranch, gci, k, lbl, cur, isId ->
                        onOpenChildExpr(branch, ci, k, lbl, cur, isId)
                    }
                )
                if (ci < blocks.size - 1) Spacer(Modifier.height(4.dp))
            }
        }
    }

    if (showPicker) {
        BlockPickerSheet(
            onDismiss = { showPicker = false },
            onPick = { type -> onAddChild(branch, type); showPicker = false }
        )
    }
}

@Composable
internal fun ChildBlockRow(
    block: BlockDef, childIndex: Int, branch: String,
    variables: List<ProjectVar>,
    allBlocks: List<BlockDef> = emptyList(),
    customFunctions: List<Script> = emptyList(),
    sceneNames: List<String> = emptyList(),
    spriteNames: List<String> = emptyList(),
    soundNames: List<String> = emptyList(),
    accentColor: Color,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onRemove: () -> Unit,
    onParamChange: (String, String) -> Unit,
    onOpenExpr: (key: String, label: String, current: String, isIdentifier: Boolean) -> Unit,
    onOpenPositionPicker: (() -> Unit)? = null,
    onOpenAnimEditor: (() -> Unit)? = null,
    onAddGrandchild: (childBranch: String, type: String) -> Unit = { _, _ -> },
    onRemoveGrandchild: (childBranch: String, grandchildIndex: Int) -> Unit = { _, _ -> },
    onGrandchildParamChange: (childBranch: String, grandchildIndex: Int, key: String, value: String) -> Unit = { _, _, _, _ -> },
    onOpenGrandchildExpr: (childBranch: String, grandchildIndex: Int, key: String, label: String, current: String, isIdentifier: Boolean) -> Unit = { _, _, _, _, _, _ -> }
) {
    val accent = categoryColor(block.category)
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .background(Surface2)
            .border(1.dp, accent.copy(0.2f), RoundedCornerShape(8.dp))
    ) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(accent))
        Column(Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(categoryIcon(block.category), null, tint = accent, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(6.dp))
                Text(block.displayName, color = TextPrim, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                if (onOpenPositionPicker != null && block.params.containsKey("x") && block.params.containsKey("y")) {
                    SmallBtn(Icons.Default.OpenWith, tint = Accent.copy(0.7f), onClick = onOpenPositionPicker)
                }
                SmallBtn(if (collapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess, onClick = onToggleCollapse)
                SmallBtn(Icons.Default.DeleteOutline, tint = Danger.copy(0.7f), onClick = { showDeleteConfirm = true })
            }
            if (!collapsed && block.params.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                if (block.type == "anim_play") {
                    AnimPlayBlockContent(
                        block = block, variables = variables,
                        spriteNames = spriteNames,
                        onParamChange = onParamChange, onOpenExpr = onOpenExpr,
                        onOpenAnimEditor = onOpenAnimEditor
                    )
                } else {
                    BlockParamContent(
                        block = block, variables = variables,
                        customFunctions = customFunctions,
                        sceneNames = sceneNames, spriteNames = spriteNames,
                        soundNames = soundNames,
                        onParamChange = onParamChange, onOpenExpr = onOpenExpr
                    )
                }
            }
            // Рендеринг children для специальных блоков
            if (!collapsed && block.children.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                when (block.type) {
                    "sim_modify" -> ModifyBlockContent(
                        block = block, variables = variables, allBlocks = allBlocks,
                        onParamChange = onParamChange, onOpenExpr = onOpenExpr,
                        onAddChild = onAddGrandchild, onRemoveChild = onRemoveGrandchild,
                        onChildParamChange = onGrandchildParamChange, onOpenChildExpr = onOpenGrandchildExpr
                    )
                    "if_block" -> IfBlockContent(
                        block = block, variables = variables,
                        allBlocks = allBlocks,
                        onParamChange = onParamChange, onOpenExpr = onOpenExpr,
                        onAddChild = onAddGrandchild, onRemoveChild = onRemoveGrandchild,
                        onChildParamChange = onGrandchildParamChange, onOpenChildExpr = onOpenGrandchildExpr
                    )
                    "for_loop", "while_loop", "wait" -> LoopBlockContent(
                        block = block, variables = variables,
                        allBlocks = allBlocks,
                        onParamChange = onParamChange, onOpenExpr = onOpenExpr,
                        onAddChild = onAddGrandchild, onRemoveChild = onRemoveGrandchild,
                        onChildParamChange = onGrandchildParamChange, onOpenChildExpr = onOpenGrandchildExpr
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = Surface2,
            icon = { Icon(Icons.Default.DeleteOutline, null, tint = Danger) },
            title = { Text("Удалить блок?", color = TextPrim) },
            text = { Text("«${block.displayName}» будет удалён.", color = TextSec) },
            confirmButton = {
                Button(onClick = { onRemove(); showDeleteConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Danger)
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Отмена", color = TextSec) }
            }
        )
    }
}

@Composable
internal fun LoopBlockContent(
    block: BlockDef,
    variables: List<ProjectVar>,
    allBlocks: List<BlockDef> = emptyList(),
    customFunctions: List<Script> = emptyList(),
    sceneNames: List<String> = emptyList(),
    spriteNames: List<String> = emptyList(),
    soundNames: List<String> = emptyList(),
    scriptId: String = "",
    onToggleChildCollapsed: ((blockId: String) -> Boolean)? = null,
    isChildCollapsed: ((blockId: String) -> Boolean)? = null,
    onParamChange: (String, String) -> Unit,
    onOpenExpr: (key: String, label: String, current: String, isIdentifier: Boolean) -> Unit,
    onAddChild: (branch: String, type: String) -> Unit,
    onRemoveChild: (branch: String, childIndex: Int) -> Unit,
    onChildParamChange: (branch: String, childIndex: Int, key: String, value: String) -> Unit,
    onOpenChildExpr: (branch: String, childIndex: Int, key: String, label: String, current: String, isIdentifier: Boolean) -> Unit,
    onUpdateChild: ((branch: String, childIndex: Int, updated: BlockDef) -> Unit)? = null
) {
    block.paramOrder.forEach { key ->
        val param = block.params[key] ?: return@forEach
        ExprChip(param = param, variables = variables,
            onClick = { onOpenExpr(key, param.label, param.value, false) })
        Spacer(Modifier.height(6.dp))
    }
    Spacer(Modifier.height(8.dp))
    val bodyBlocks = block.children["body"] ?: emptyList()
    val branchLabel = when (block.type) {
        "wait" -> "Блоки таймера"
        "while_loop" -> "Тело цикла (пока)"
        else -> "Тело цикла"
    }
    IfBranchSection(
        label = branchLabel,
        color = categoryColor(BlockCategory.CONTROL),
        branch = "body",
        blocks = bodyBlocks,
        variables = variables,
        customFunctions = customFunctions,
        scriptId = scriptId,
        onToggleChildCollapsed = onToggleChildCollapsed,
        isChildCollapsed = isChildCollapsed,
        onAddChild = onAddChild,
        onRemoveChild = onRemoveChild,
        onChildParamChange = onChildParamChange,
        onOpenChildExpr = onOpenChildExpr,
        onUpdateChild = if (onUpdateChild != null) {{ ci, upd -> onUpdateChild("body", ci, upd) }} else null,
        allBlocks = allBlocks, sceneNames = sceneNames, spriteNames = spriteNames, soundNames = soundNames
    )
}

@Composable
internal fun PhysicsBlockContent(
    block: BlockDef,
    variables: List<ProjectVar>,
    onParamChange: (String, String) -> Unit,
    onOpenExpr: (key: String, label: String, current: String, isIdentifier: Boolean) -> Unit
) {
    val nameParam = block.params["name"]!!
    ObjectNameChip(param = nameParam, variables = variables,
        onClick = { onOpenExpr("name", nameParam.label, nameParam.value, false) })
    Spacer(Modifier.height(8.dp))

    // Гравитация
    val gravParam = block.params["gravity"]!!
    ExprChip(param = gravParam, variables = variables,
        onClick = { onOpenExpr("gravity", gravParam.label, gravParam.value, false) })
    Spacer(Modifier.height(6.dp))

    // Статический
    val staticParam = block.params["static"]!!
    BoolToggle(param = staticParam.copy(label = "Статический (нельзя двигать)"), onChange = { onParamChange("static", it) })
    Spacer(Modifier.height(6.dp))

    // Упругость
    val bounceParam = block.params["bounciness"]!!
    ExprChip(param = bounceParam, variables = variables,
        onClick = { onOpenExpr("bounciness", bounceParam.label, bounceParam.value, false) })
    Spacer(Modifier.height(6.dp))

    // Масса
    val massParam = block.params["mass"]!!
    ExprChip(param = massParam, variables = variables,
        onClick = { onOpenExpr("mass", massParam.label, massParam.value, false) })
    Spacer(Modifier.height(6.dp))

    // Начальная скорость X
    val vxParam = block.params["vx"]!!
    ExprChip(param = vxParam, variables = variables,
        onClick = { onOpenExpr("vx", vxParam.label, vxParam.value, false) })
    Spacer(Modifier.height(6.dp))

    // Начальная скорость Y
    val vyParam = block.params["vy"]!!
    ExprChip(param = vyParam, variables = variables,
        onClick = { onOpenExpr("vy", vyParam.label, vyParam.value, false) })
}

@Composable
internal fun HitboxBlockContent(
    block: BlockDef,
    variables: List<ProjectVar>,
    onOpenExpr: (key: String, label: String, current: String, isIdentifier: Boolean) -> Unit,
    onOpenHitboxEditor: (() -> Unit)? = null
) {
    val nameParam = block.params["name"]!!
    ObjectNameChip(param = nameParam, variables = variables,
        onClick = { onOpenExpr("name", nameParam.label, nameParam.value, false) })
    Spacer(Modifier.height(8.dp))

    val typeVal = block.params["type"]?.value ?: "auto"
    val pointsVal = block.params["points"]?.value ?: ""
    val pointCount = if (pointsVal.isBlank()) 0 else pointsVal.split(";").count { it.isNotBlank() }
    val physicsColor = Color(0xFF22D3EE)

    if (typeVal == "manual" && pointCount > 0) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(physicsColor.copy(0.1f))
                .border(1.dp, physicsColor.copy(0.4f), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Hexagon, null, tint = physicsColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Ручной хитбокс: $pointCount точек", color = physicsColor, fontSize = 13.sp, modifier = Modifier.weight(1f))
            if (onOpenHitboxEditor != null) {
                TextButton(onClick = onOpenHitboxEditor, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                    Text("Изменить", color = physicsColor, fontSize = 12.sp)
                }
            }
        }
    } else {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(physicsColor.copy(0.08f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.CropFree, null, tint = physicsColor.copy(0.7f), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Авто (по размеру объекта)", color = physicsColor.copy(0.8f), fontSize = 12.sp, modifier = Modifier.weight(1f))
            if (onOpenHitboxEditor != null) {
                TextButton(onClick = onOpenHitboxEditor, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                    Text("Нарисовать", color = physicsColor, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
internal fun AnimPlayBlockContent(
    block: BlockDef,
    variables: List<ProjectVar>,
    spriteNames: List<String>,
    onParamChange: (String, String) -> Unit,
    onOpenExpr: (key: String, label: String, current: String, isIdentifier: Boolean) -> Unit,
    onOpenAnimEditor: (() -> Unit)? = null
) {
    val nameParam = block.params["name"]
    if (nameParam != null) {
        ObjectNameChip(param = nameParam, variables = variables,
            onClick = { onOpenExpr("name", nameParam.label, nameParam.value, false) })
        Spacer(Modifier.height(8.dp))
    }

    val spriteName = block.params["sprite"]?.value ?: ""
    val cols = block.params["cols"]?.value ?: "4"
    val rows = block.params["rows"]?.value ?: "1"
    val startFrame = block.params["startFrame"]?.value ?: "0"
    val endFrame = block.params["endFrame"]?.value ?: "0"
    val fps = block.params["fps"]?.value ?: "12"
    val animColor = Color(0xFFF59E0B)

    val offX = block.params["offsetX"]?.value ?: "0"
    val offY = block.params["offsetY"]?.value ?: "0"

    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Surface3.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onOpenAnimEditor != null) { onOpenAnimEditor?.invoke() }
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Movie, null, tint = animColor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Редактор анимации спрайт-листа", color = TextPrim, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("Сетка, смещения, кадры, FPS и предпросмотр", color = TextSec, fontSize = 11.sp)
                }
                if (onOpenAnimEditor != null) {
                    Button(
                        onClick = onOpenAnimEditor,
                        colors = ButtonDefaults.buttonColors(containerColor = animColor),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Icon(Icons.Default.Tune, null, tint = Navy900, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Настроить", color = Navy900, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(color = Surface2, shape = RoundedCornerShape(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Image, null, tint = if (spriteName.isNotBlank()) Accent else Danger, modifier = Modifier.size(12.dp))
                        Text(
                            if (spriteName.isNotBlank()) spriteName else "Нет спрайта",
                            color = if (spriteName.isNotBlank()) TextPrim else Danger,
                            fontSize = 11.sp
                        )
                    }
                }
                Surface(color = Surface2, shape = RoundedCornerShape(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.GridOn, null, tint = TextSec, modifier = Modifier.size(12.dp))
                        Text("${cols}×$rows", color = TextPrim, fontSize = 11.sp)
                    }
                }
                Surface(color = Surface2, shape = RoundedCornerShape(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.ViewCarousel, null, tint = TextSec, modifier = Modifier.size(12.dp))
                        val frameText = if (endFrame == "0" || endFrame.isBlank()) "0..все" else "$startFrame..$endFrame"
                        Text(frameText, color = TextPrim, fontSize = 11.sp)
                    }
                }
                Surface(color = Surface2, shape = RoundedCornerShape(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Speed, null, tint = animColor, modifier = Modifier.size(12.dp))
                        Text("$fps FPS", color = animColor, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
                if ((offX != "0" && offX.isNotBlank()) || (offY != "0" && offY.isNotBlank())) {
                    Surface(color = Surface2, shape = RoundedCornerShape(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Tune, null, tint = TextSec, modifier = Modifier.size(12.dp))
                            Text("+$offX,+$offY", color = TextSec, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(8.dp))
    val spriteParam = block.params["sprite"]
    if (spriteParam != null) {
        SpriteChip(param = spriteParam, spriteNames = spriteNames, onChange = { onParamChange("sprite", it) })
        Spacer(Modifier.height(6.dp))
    }
    val loopParam = block.params["loop"]
    if (loopParam != null) {
        BoolToggle(param = loopParam.copy(label = "Зациклить анимацию"), onChange = { onParamChange("loop", it) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModifyBlockContent(
    block: BlockDef,
    variables: List<ProjectVar>,
    allBlocks: List<BlockDef>,
    onParamChange: (String, String) -> Unit,
    onOpenExpr: (key: String, label: String, current: String, isIdentifier: Boolean) -> Unit,
    onAddChild: (branch: String, type: String) -> Unit,
    onRemoveChild: (branch: String, childIndex: Int) -> Unit,
    onChildParamChange: (branch: String, childIndex: Int, key: String, value: String) -> Unit,
    onOpenChildExpr: (branch: String, childIndex: Int, key: String, label: String, current: String, isIdentifier: Boolean) -> Unit
) {
    // Имя объекта
    val nameParam = block.params["name"]!!
    ObjectNameChip(param = nameParam, variables = variables,
        onClick = { onOpenExpr("name", nameParam.label, nameParam.value, false) })
    Spacer(Modifier.height(10.dp))

    // Список свойств
    val props = block.children["props"] ?: emptyList()
    var showPropPicker by remember { mutableStateOf(false) }
    var pendingPropKey by remember { mutableStateOf<String?>(null) }
    
    // Устанавливаем параметр prop после добавления нового блока
    LaunchedEffect(props.size, pendingPropKey) {
        pendingPropKey?.let { propKey ->
            val lastIndex = props.size - 1
            if (lastIndex >= 0) {
                onChildParamChange("props", lastIndex, "prop", propKey)
                pendingPropKey = null
            }
        }
    }
    
    // Определяем доступные свойства на основе имени объекта
    val objectName = nameParam.value.trim()
    val availableProps = remember(objectName, allBlocks) {
        when {
            objectName.isBlank() -> emptyList()
            else -> {
                // Ищем блок создания этого объекта
                val creationBlock = allBlocks.find { 
                    (it.type == "sim_create" || it.type == "sim_text" || it.type == "sim_joystick") &&
                    it.params["name"]?.value == objectName
                }
                val hasPhysics = allBlocks.any {
                    it.type == "sim_physics" && it.params["name"]?.value == objectName
                }
                
                when (creationBlock?.type) {
                    "sim_create" -> buildList {
                        addAll(listOf(
                            "x" to "X позиция", "y" to "Y позиция",
                            "width" to "Ширина", "height" to "Высота",
                            "radius" to "Скругление", "color" to "Цвет",
                            "visible" to "Видимость", "rotation" to "Вращение",
                            "sprite" to "Спрайт", "spriteAlpha" to "Прозрачность спрайта",
                            "spriteScaleX" to "Масштаб спрайта X", "spriteScaleY" to "Масштаб спрайта Y"
                        ))
                        if (hasPhysics) addAll(listOf(
                            "physics_enabled" to "Физика вкл/выкл",
                            "physics_gravity" to "Гравитация",
                            "physics_static" to "Статический",
                            "physics_bounciness" to "Упругость",
                            "physics_mass" to "Масса",
                            "physics_vx" to "Скорость X",
                            "physics_vy" to "Скорость Y"
                        ))
                    }
                    "sim_sprite" -> buildList {
                        addAll(listOf(
                            "x" to "X позиция", "y" to "Y позиция",
                            "width" to "Ширина", "height" to "Высота",
                            "visible" to "Видимость", "rotation" to "Вращение",
                            "sprite" to "Спрайт", "spriteAlpha" to "Прозрачность спрайта",
                            "spriteScaleX" to "Масштаб спрайта X", "spriteScaleY" to "Масштаб спрайта Y"
                        ))
                        if (hasPhysics) addAll(listOf(
                            "physics_enabled" to "Физика вкл/выкл",
                            "physics_gravity" to "Гравитация",
                            "physics_static" to "Статический",
                            "physics_bounciness" to "Упругость",
                            "physics_mass" to "Масса",
                            "physics_vx" to "Скорость X",
                            "physics_vy" to "Скорость Y"
                        ))
                    }
                    "sim_text" -> listOf(
                        "x" to "X позиция", "y" to "Y позиция",
                        "width" to "Ширина", "height" to "Высота",
                        "visible" to "Видимость", "rotation" to "Вращение",
                        "label" to "Текст", "fontSize" to "Размер шрифта",
                        "bold" to "Жирный", "textColor" to "Цвет текста"
                    )
                    "sim_joystick" -> listOf(
                        "x" to "X позиция", "y" to "Y позиция",
                        "baseRadius" to "Радиус базы", "knobRadius" to "Радиус ручки",
                        "baseColor" to "Цвет базы", "knobColor" to "Цвет ручки",
                        "speed" to "Скорость", "directional" to "Поворот по направлению"
                    )
                    else -> {
                        // Проверяем — может это камера
                        val isCam = allBlocks.any { it.type == "sim_camera" && it.params["name"]?.value == objectName }
                        if (isCam) listOf(
                            "target"    to "Объект слежения",
                            "smoothing" to "Плавность",
                            "enabled"   to "Включена"
                        ) else emptyList()
                    }
                }
            }
        }
    }
    
    val usedProps = props.mapNotNull { it.params["prop"]?.value }.toSet()
    val selectableProps = availableProps.filter { it.first !in usedProps }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .background(Surface3)
            .border(1.dp, Accent.copy(0.35f), RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Tune, null, tint = Accent, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(8.dp))
            Text("Свойства (${props.size})", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            if (selectableProps.isNotEmpty()) {
                IconButton(onClick = { showPropPicker = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Add, "Добавить свойство", tint = Accent, modifier = Modifier.size(16.dp))
                }
            }
        }
        
        when {
            objectName.isBlank() -> {
                Text("Сначала укажи имя объекта", color = Warning.copy(0.7f), fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp))
            }
            availableProps.isEmpty() -> {
                Text("Объект «$objectName» не найден в скрипте", color = Danger.copy(0.7f), fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp))
            }
            props.isEmpty() -> {
                Text("Нет свойств — нажми + чтобы добавить", color = TextSec.copy(0.5f), fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp))
            }
            else -> {
                Spacer(Modifier.height(6.dp))
                props.forEachIndexed { ci, prop ->
                    ModifyPropRow(
                        prop = prop, childIndex = ci,
                        variables = variables,
                        onRemove = { onRemoveChild("props", ci) },
                        onParamChange = { k, v -> onChildParamChange("props", ci, k, v) },
                        onOpenExpr = { k, lbl, cur, isId -> onOpenChildExpr("props", ci, k, lbl, cur, isId) }
                    )
                    if (ci < props.size - 1) Spacer(Modifier.height(4.dp))
                }
            }
        }
    }

    if (showPropPicker) {
        ModalBottomSheet(onDismissRequest = { showPropPicker = false }, containerColor = Surface1,
            dragHandle = {
                Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Surface3))
                }
            }
        ) {
            Text("Выбери свойство", color = TextPrim, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
                items(selectableProps.size) { i ->
                    val (propKey, propLabel) = selectableProps[i]
                    Card(onClick = {
                        onAddChild("props", "modify_prop")
                        pendingPropKey = propKey
                        showPropPicker = false
                    },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Surface2)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Tune, null, tint = Accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(propLabel, color = TextPrim, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ModifyPropRow(
    prop: BlockDef, childIndex: Int,
    variables: List<ProjectVar>,
    onRemove: () -> Unit,
    onParamChange: (String, String) -> Unit,
    onOpenExpr: (key: String, label: String, current: String, isIdentifier: Boolean) -> Unit
) {
    val propKey = prop.params["prop"]?.value ?: ""
    val propLabel = when (propKey) {
        "x" -> "X позиция"
        "y" -> "Y позиция"
        "width" -> "Ширина"
        "height" -> "Высота"
        "radius" -> "Скругление"
        "color" -> "Цвет"
        "visible" -> "Видимость"
        "rotation" -> "Вращение"
        "label" -> "Текст"
        "fontSize" -> "Размер шрифта"
        "bold" -> "Жирный"
        "textColor" -> "Цвет текста"
        "baseRadius" -> "Радиус базы"
        "knobRadius" -> "Радиус ручки"
        "baseColor" -> "Цвет базы"
        "knobColor" -> "Цвет ручки"
        "speed" -> "Скорость"
        "directional" -> "Поворот по направлению"
        "physics_enabled" -> "Физика вкл/выкл"
        "physics_gravity" -> "Гравитация"
        "physics_static" -> "Статический"
        "physics_bounciness" -> "Упругость"
        "physics_mass" -> "Масса"
        "physics_vx" -> "Скорость X"
        "physics_vy" -> "Скорость Y"
        "target"    -> "Объект слежения"
        "smoothing" -> "Плавность камеры"
        else -> propKey
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .background(Surface2)
            .border(1.dp, Accent.copy(0.2f), RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Tune, null, tint = Accent, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(6.dp))
            Text(propLabel, color = TextPrim, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            SmallBtn(Icons.Default.DeleteOutline, tint = Danger.copy(0.7f), onClick = onRemove)
        }
        Spacer(Modifier.height(6.dp))
        
        val valueParam = prop.params["value"] ?: BlockParam("", "Значение", "")
        when (propKey) {
            "color", "baseColor", "knobColor", "textColor" ->
                ColorField(param = valueParam, onChange = { onParamChange("value", it) })
            "visible", "bold", "directional", "physics_enabled", "physics_static", "enabled" ->
                BoolToggle(param = valueParam.copy(label = "Значение"), onChange = { onParamChange("value", it) })
            else ->
                ExprChip(param = valueParam.copy(label = "Значение"), variables = variables,
                    onClick = { onOpenExpr("value", "Значение", valueParam.value, false) })
        }
    }
}
