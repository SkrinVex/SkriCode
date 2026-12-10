package su.SkrinVex.SkriCode.ui.editor

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import su.SkrinVex.SkriCode.block.*
import su.SkrinVex.SkriCode.data.ProjectVar
import su.SkrinVex.SkriCode.data.Script
import su.SkrinVex.SkriCode.ui.theme.*

@Composable
internal fun BlockParamContent(
    block: BlockDef,
    variables: List<ProjectVar>,
    customFunctions: List<Script> = emptyList(),
    sceneNames: List<String> = emptyList(),
    spriteNames: List<String> = emptyList(),
    soundNames: List<String> = emptyList(),
    onParamChange: (String, String) -> Unit,
    onOpenExpr: (key: String, label: String, current: String, isIdentifier: Boolean) -> Unit
) {
    block.paramOrder.forEach { key ->
        val param = block.params[key] ?: return@forEach
        when {
            block.type == "set_var" && key == "name" ->
                VarNameChip(value = param.value, label = param.label, variables = variables,
                    onClick = { onOpenExpr(key, param.label, param.value, true) })
            block.type == "set_tag" && key == "tag" ->
                TagNameChip(value = param.value, label = param.label,
                    onClick = { onOpenExpr(key, param.label, param.value, true) })
            block.type == "set_tag" && key == "object" ->
                ObjectNameChip(param = param, variables = variables,
                    onClick = { onOpenExpr(key, param.label, param.value, false) })
            (block.type == "table_set" || block.type == "table_get") && key == "table" ->
                TableNameChip(value = param.value, label = param.label,
                    onClick = { onOpenExpr(key, param.label, param.value, true) })
            (block.type == "table_get") && key == "var" ->
                VarNameChip(value = param.value, label = param.label, variables = variables,
                    onClick = { onOpenExpr(key, param.label, param.value, true) })
            (block.type == "save_table" || block.type == "load_table") && key == "table" ->
                TableNameChip(value = param.value, label = param.label,
                    onClick = { onOpenExpr(key, param.label, param.value, true) })
            block.type == "load_var" && key == "var" ->
                VarNameChip(value = param.value, label = param.label, variables = variables,
                    onClick = { onOpenExpr(key, param.label, param.value, true) })
            block.type == "sim_text_input" && key == "var" ->
                VarNameChip(value = param.value, label = param.label, variables = variables,
                    onClick = { onOpenExpr(key, param.label, param.value, true) })
            block.type == "call_func" && key == "name" ->
                FunctionChip(param = param, customFunctions = customFunctions,
                    onChange = { onParamChange(key, it) })
            block.type == "call_func" && key == "return_var" ->
                VarNameChip(value = param.value, label = param.label, variables = variables,
                    onClick = { onOpenExpr(key, param.label, param.value, true) })
            block.type == "sim_text_input" && key == "multiline" ->
                BoolToggle(param = param, onChange = { onParamChange(key, it) })
            block.type == "sim_text_input" && key == "trigger" -> {
                if (block.params["multiline"]?.value == "true") {
                    return@forEach
                }
                TriggerToggle(value = param.value, onChange = { onParamChange(key, it) })
            }
            block.type == "sim_text_input" && key == "button" -> {
                val isMulti = block.params["multiline"]?.value == "true"
                val isButtonTrigger = block.params["trigger"]?.value == "button"
                if (isMulti || isButtonTrigger) {
                    ObjectNameChip(param = param, variables = variables,
                        onClick = { onOpenExpr(key, param.label, param.value, false) })
                } else {
                    return@forEach
                }
            }
            block.type == "scene_switch" && key == "scene" ->
                SceneChip(param = param, sceneNames = sceneNames,
                    onChange = { onParamChange(key, it) })
            (block.type == "set_texture" || block.type == "sim_sprite" || block.type == "anim_play") && key == "sprite" ->
                SpriteChip(param = param, spriteNames = spriteNames,
                    onChange = { onParamChange(key, it) })
            (block.category == BlockCategory.AUDIO || block.type == "sound_play" || block.type == "sound_stop" || block.type == "music_play") && key == "sound" ->
                SoundChip(param = param, soundNames = soundNames,
                    onChange = { onParamChange(key, it) })
            (block.category == BlockCategory.AUDIO || block.type == "anim_play") && key == "loop" ->
                BoolToggle(param = param, onChange = { onParamChange(key, it) })
            (block.type == "save_var" || block.type == "load_var" || block.type == "save_table" || block.type == "load_table") && key == "encrypt" ->
                EncryptToggle(param = param, onChange = { onParamChange(key, it) })
            (key == "target" || (key == "name" && block.type != "sim_create" && block.type != "sim_text" && block.type != "sim_joystick" && block.type != "particle_emitter")) && (block.category == BlockCategory.SIMULATION || block.category == BlockCategory.SPRITE || block.category == BlockCategory.PHYSICS) ->
                ObjectNameChip(param = param, variables = variables,
                    onClick = { onOpenExpr(key, param.label, param.value, false) })
            key == "name" && (block.type == "sim_create" || block.type == "sim_text" || block.type == "sim_joystick" || block.type == "particle_emitter") ->
                ExprChip(param = param, variables = variables,
                    onClick = { onOpenExpr(key, param.label, param.value, false) })
            key == "color" || key == "baseColor" || key == "knobColor" || key == "textColor" || key == "colorStart" || key == "colorEnd" ->
                ColorField(param = param, onChange = { onParamChange(key, it) })
            block.type == "sim_move" && key == "mode" ->
                MoveModeToggle(value = param.value, onChange = { onParamChange(key, it) })
            (block.type == "sim_rotate") && key == "mode" ->
                RotateModeToggle(value = param.value, onChange = { onParamChange(key, it) })
            key == "bold" || (block.type == "sim_joystick" && key == "directional") ||
            (block.type == "sim_camera" && key == "enabled") || (block.type == "camera_toggle" && key == "enabled") ||
            (block.type == "physics_toggle" && key == "enabled") || (block.type == "sim_physics" && key == "static") ->
                BoolToggle(param = param, onChange = { onParamChange(key, it) })
            key == "op" || key == "op1" || key == "op2" ->
                OperatorSelector(param = param, onChange = { onParamChange(key, it) })
            else ->
                ExprChip(param = param, variables = variables,
                    onClick = { onOpenExpr(key, param.label, param.value, false) })
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
internal fun MoveBlockDialog(
    currentIndex: Int,
    totalBlocks: Int,
    onDismiss: () -> Unit,
    onMove: (targetIndex: Int) -> Unit
) {
    var mode by remember { mutableStateOf("above") } // "above" (над) or "below" (под)
    val defaultTarget = if (mode == "above") {
        if (currentIndex > 0) "$currentIndex" else if (totalBlocks > 1) "2" else "1"
    } else {
        "${(currentIndex + 2).coerceAtMost(totalBlocks)}"
    }
    var targetText by remember { mutableStateOf(defaultTarget) }
    val currentNumber = currentIndex + 1
    val parsed = targetText.toIntOrNull()
    val isValid = parsed != null && parsed in 1..totalBlocks && parsed != currentNumber

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        title = {
            Text("Переместить блок №$currentNumber", color = TextPrim, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Укажите номер блока, относительно которого нужно переместить текущий блок:",
                    color = TextSec,
                    fontSize = 13.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Surface3)
                ) {
                    listOf("above" to "Над блоком", "below" to "Под блок").forEach { (m, label) ->
                        val active = mode == m
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Accent.copy(0.2f) else Color.Transparent)
                                .border(if (active) 1.dp else 0.dp, if (active) Accent else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable {
                                    mode = m
                                    if (m == "above") {
                                        targetText = if (currentIndex > 0) "$currentIndex" else if (totalBlocks > 1) "2" else "1"
                                    } else {
                                        targetText = "${(currentIndex + 2).coerceAtMost(totalBlocks)}"
                                    }
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                color = if (active) Accent else TextSec,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Номер блока (1..$totalBlocks)", color = TextSec) },
                    placeholder = { Text("1", color = TextSec.copy(0.5f)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = targetText.isNotEmpty() && !isValid,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrim,
                        unfocusedTextColor = TextPrim,
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Surface3,
                        focusedLabelColor = Accent,
                        unfocusedLabelColor = TextSec,
                        errorBorderColor = Danger,
                        errorLabelColor = Danger
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (targetText.isNotEmpty() && !isValid) {
                    val errMsg = if (parsed == null || parsed !in 1..totalBlocks) {
                        "Введите число от 1 до $totalBlocks"
                    } else {
                        "Блок уже находится на этой позиции"
                    }
                    Text(errMsg, color = Danger, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsed != null && parsed in 1..totalBlocks) {
                        val target0 = parsed - 1
                        val newIndex = if (mode == "above") {
                            if (currentIndex > target0) target0 else target0 - 1
                        } else {
                            if (currentIndex > target0) target0 + 1 else target0
                        }
                        onMove(newIndex.coerceIn(0, totalBlocks - 1))
                        onDismiss()
                    }
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) {
                Text("Переместить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = TextSec)
            }
        }
    )
}

@Composable
internal fun BlockCard(
    block: BlockDef, index: Int, total: Int,
    variables: List<ProjectVar>,
    allBlocks: List<BlockDef> = emptyList(),
    customFunctions: List<Script> = emptyList(),
    sceneNames: List<String> = emptyList(),
    spriteNames: List<String> = emptyList(),
    soundNames: List<String> = emptyList(),
    collapsed: Boolean,
    scriptId: String = "",
    onToggleCollapse: () -> Unit,
    onToggleChildCollapsed: ((blockId: String) -> Boolean)? = null,
    isChildCollapsed: ((blockId: String) -> Boolean)? = null,
    onRemove: () -> Unit,
    onToggleEnabled: () -> Unit = {},
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    canMoveUp: Boolean = index > 0,
    canMoveDown: Boolean = index < total - 1,
    onMoveTo: ((targetIndex: Int) -> Unit)? = null,
    onDuplicate: () -> Unit,
    onParamChange: (String, String) -> Unit,
    onOpenExpr: (key: String, label: String, current: String, isIdentifier: Boolean) -> Unit,
    onCopyBlock: (() -> Unit)? = null,
    onSendToBackpack: (() -> Unit)? = null,
    onOpenPositionPicker: ((block: BlockDef) -> Unit)? = null,
    onOpenHitboxEditor: ((block: BlockDef) -> Unit)? = null,
    onOpenAnimEditor: ((block: BlockDef) -> Unit)? = null,
    onAddChild: (branch: String, type: String) -> Unit = { _, _ -> },
    onRemoveChild: (branch: String, childIndex: Int) -> Unit = { _, _ -> },
    onChildParamChange: (branch: String, childIndex: Int, key: String, value: String) -> Unit = { _, _, _, _ -> },
    onOpenChildExpr: (branch: String, childIndex: Int, key: String, label: String, current: String, isIdentifier: Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onOpenChildPositionPicker: ((branch: String, childIndex: Int, block: BlockDef) -> Unit)? = null,
    onOpenChildAnimEditor: ((branch: String, childIndex: Int, block: BlockDef) -> Unit)? = null,
    onUpdateChild: ((branch: String, childIndex: Int, updated: BlockDef) -> Unit)? = null,
    indentStart: Dp = 0.dp
) {
    val accent = categoryColor(block.category)
    var showContextMenu by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }

    // Специальный рендеринг для open/close блоков
    val isOpen = block.type in setOf("if_open", "for_loop_open", "while_loop_open", "wait_open")
    val isClose = block.type in setOf("if_close", "for_loop_close", "while_loop_close", "wait_close")
    val isElse = block.type == "else_block"
    if (isOpen || isClose || isElse) {
        OpenCloseBlockCard(
            block = block,
            isOpen = isOpen,
            index = index,
            total = total,
            variables = variables,
            customFunctions = customFunctions,
            canMoveUp = canMoveUp,
            canMoveDown = canMoveDown,
            collapsed = collapsed,
            onToggleCollapse = onToggleCollapse,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown,
            onMoveTo = onMoveTo,
            onDuplicate = onDuplicate,
            onCopyBlock = onCopyBlock,
            onSendToBackpack = onSendToBackpack,
            onRemove = onRemove,
            onToggleEnabled = onToggleEnabled,
            onParamChange = onParamChange,
            onOpenExpr = onOpenExpr,
            indentStart = indentStart
        )
        return
    }

    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize()
            .padding(start = indentStart)
            .alpha(if (block.enabled) 1f else 0.45f)
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { showContextMenu = true }
                )
            },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Surface2)
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(3.dp).background(accent))
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center) {
                        Text("${index + 1}", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(categoryIcon(block.category), null, tint = accent, modifier = Modifier.size(14.dp))
                            Text(block.displayName, color = TextPrim, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            if (!block.enabled && block.type != "comment") {
                                Box(
                                    Modifier.clip(RoundedCornerShape(4.dp)).background(Danger.copy(alpha = 0.18f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text("ВЫКЛ", color = Danger, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(block.description, color = TextSec, fontSize = 11.sp)
                    }
                    SmallBtn(Icons.Default.KeyboardArrowUp, enabled = index > 0, onClick = onMoveUp)
                    SmallBtn(Icons.Default.KeyboardArrowDown, enabled = index < total - 1, onClick = onMoveDown)
                    val hasPosition = block.params.containsKey("x") && block.params.containsKey("y")
                    if (hasPosition && onOpenPositionPicker != null) {
                        SmallBtn(Icons.Default.OpenWith, tint = Color(0xFF00E5FF), onClick = { onOpenPositionPicker(block) })
                    }
                    SmallBtn(
                        if (collapsed) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        tint = accent.copy(alpha = 0.7f),
                        onClick = onToggleCollapse
                    )
                }
                if (!collapsed) {
                    when (block.type) {
                        "comment" -> {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Surface3)
                            Spacer(Modifier.height(10.dp))
                            val param = block.params["text"]!!
                            OutlinedTextField(
                                value = param.value,
                                onValueChange = { onParamChange("text", it) },
                                placeholder = { Text("Заметка...", color = TextSec) },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2, maxLines = 6,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accent, focusedLabelColor = accent,
                                    cursorColor = accent, focusedTextColor = TextPrim, unfocusedTextColor = TextPrim
                                )
                            )
                        }
                        "if_block" -> {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Surface3)
                            Spacer(Modifier.height(10.dp))
                            IfBlockContent(
                                block = block, variables = variables,
                                allBlocks = allBlocks,
                                customFunctions = customFunctions,
                                sceneNames = sceneNames, spriteNames = spriteNames,
                                soundNames = soundNames,
                                scriptId = scriptId,
                                onToggleChildCollapsed = onToggleChildCollapsed,
                                isChildCollapsed = isChildCollapsed,
                                onParamChange = onParamChange, onOpenExpr = onOpenExpr,
                                onAddChild = onAddChild, onRemoveChild = onRemoveChild,
                                onChildParamChange = onChildParamChange, onOpenChildExpr = onOpenChildExpr,
                                onOpenChildPositionPicker = onOpenChildPositionPicker,
                                onOpenChildAnimEditor = onOpenChildAnimEditor,
                                onUpdateChild = onUpdateChild
                            )
                        }
                        "for_loop", "while_loop", "wait" -> {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Surface3)
                            Spacer(Modifier.height(10.dp))
                            LoopBlockContent(
                                block = block, variables = variables,
                                allBlocks = allBlocks,
                                customFunctions = customFunctions,
                                sceneNames = sceneNames, spriteNames = spriteNames,
                                soundNames = soundNames,
                                scriptId = scriptId,
                                onToggleChildCollapsed = onToggleChildCollapsed,
                                isChildCollapsed = isChildCollapsed,
                                onParamChange = onParamChange, onOpenExpr = onOpenExpr,
                                onAddChild = onAddChild, onRemoveChild = onRemoveChild,
                                onChildParamChange = onChildParamChange, onOpenChildExpr = onOpenChildExpr,
                                onUpdateChild = onUpdateChild
                            )
                        }
                        "sim_modify" -> {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Surface3)
                            Spacer(Modifier.height(10.dp))
                            ModifyBlockContent(
                                block = block, variables = variables,
                                allBlocks = allBlocks,
                                onParamChange = onParamChange, onOpenExpr = onOpenExpr,
                                onAddChild = onAddChild, onRemoveChild = onRemoveChild,
                                onChildParamChange = onChildParamChange, onOpenChildExpr = onOpenChildExpr
                            )
                        }
                        "sim_physics" -> {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Surface3)
                            Spacer(Modifier.height(10.dp))
                            PhysicsBlockContent(block = block, variables = variables,
                                onParamChange = onParamChange, onOpenExpr = onOpenExpr)
                        }
                        "sim_hitbox" -> {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Surface3)
                            Spacer(Modifier.height(10.dp))
                            HitboxBlockContent(
                                block = block, variables = variables,
                                onOpenExpr = onOpenExpr,
                                onOpenHitboxEditor = if (onOpenHitboxEditor != null) {{ onOpenHitboxEditor(block) }} else null
                            )
                        }
                        "anim_play" -> {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Surface3)
                            Spacer(Modifier.height(10.dp))
                            AnimPlayBlockContent(
                                block = block, variables = variables,
                                spriteNames = spriteNames,
                                onParamChange = onParamChange, onOpenExpr = onOpenExpr,
                                onOpenAnimEditor = if (onOpenAnimEditor != null) {{ onOpenAnimEditor(block) }} else null
                            )
                        }
                        "physics_toggle" -> {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Surface3)
                            Spacer(Modifier.height(10.dp))
                            val param = block.params["enabled"]!!
                            BoolToggle(param = param.copy(label = "Физика включена"), onChange = { onParamChange("enabled", it) })
                        }
                        "camera_toggle" -> {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Surface3)
                            Spacer(Modifier.height(10.dp))
                            val nameParam = block.params["name"]!!
                            ExprChip(param = nameParam, variables = variables,
                                onClick = { onOpenExpr("name", nameParam.label, nameParam.value, false) })
                            Spacer(Modifier.height(6.dp))
                            val enabledParam = block.params["enabled"]!!
                            BoolToggle(param = enabledParam.copy(label = "Камера включена"), onChange = { onParamChange("enabled", it) })
                        }
                        "sim_stop" -> {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "⚠ Останавливает выполнение скрипта. Блоки после этого не выполнятся.",
                                color = Warning.copy(alpha = 0.8f), fontSize = 11.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Warning.copy(alpha = 0.08f))
                                    .padding(8.dp)
                            )
                        }
                        else -> {
                            if (block.params.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = Surface3)
                                Spacer(Modifier.height(10.dp))
                                BlockParamContent(
                                    block = block, variables = variables,
                                    customFunctions = customFunctions,
                                    sceneNames = sceneNames, spriteNames = spriteNames,
                                    soundNames = soundNames,
                                    onParamChange = onParamChange, onOpenExpr = onOpenExpr
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showContextMenu) {
        AlertDialog(
            onDismissRequest = { showContextMenu = false },
            containerColor = Surface2,
            title = { Text("Действия с блоком №${index + 1}", color = TextPrim, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (block.type != "comment") {
                        Button(
                            onClick = { onToggleEnabled(); showContextMenu = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = if (block.enabled) Color(0xFF4B5563) else Success)
                        ) {
                            Icon(if (block.enabled) Icons.AutoMirrored.Filled.Comment else Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (block.enabled) "Отключить (закомментировать)" else "Включить блок")
                        }
                    }
                    Button(
                        onClick = { onDuplicate(); showContextMenu = false },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent)
                    ) {
                        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Дублировать блок")
                    }
                    if (onCopyBlock != null) {
                        Button(
                            onClick = { onCopyBlock(); showContextMenu = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2F3E))
                        ) {
                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Копировать блок")
                        }
                    }
                    if (onSendToBackpack != null) {
                        Button(
                            onClick = { onSendToBackpack(); showContextMenu = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF472B6).copy(alpha = 0.85f))
                        ) {
                            Icon(Icons.Default.Backpack, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Отправить в рюкзак")
                        }
                    }
                    if (total > 1 && onMoveTo != null) {
                        Button(
                            onClick = { showContextMenu = false; showMoveDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E384D))
                        ) {
                            Icon(Icons.Default.SwapVert, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Переместить блок (над / под)...")
                        }
                    }
                    Button(
                        onClick = { onRemove(); showContextMenu = false },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Danger)
                    ) {
                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Удалить блок")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showContextMenu = false }) {
                    Text("Отмена", color = TextSec)
                }
            }
        )
    }

    if (showMoveDialog && onMoveTo != null) {
        MoveBlockDialog(
            currentIndex = index,
            totalBlocks = total,
            onDismiss = { showMoveDialog = false },
            onMove = onMoveTo
        )
    }
}

@Composable
internal fun OpenCloseBlockCard(
    block: BlockDef,
    isOpen: Boolean,
    index: Int,
    total: Int = 1,
    variables: List<ProjectVar>,
    customFunctions: List<Script> = emptyList(),
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    collapsed: Boolean = false,
    onToggleCollapse: () -> Unit = {},
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onMoveTo: ((targetIndex: Int) -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onCopyBlock: (() -> Unit)? = null,
    onSendToBackpack: (() -> Unit)? = null,
    onRemove: () -> Unit,
    onToggleEnabled: () -> Unit = {},
    onParamChange: (String, String) -> Unit,
    onOpenExpr: (key: String, label: String, current: String, isIdentifier: Boolean) -> Unit,
    indentStart: Dp = 0.dp
) {
    val accent = categoryColor(block.category)
    val isElse = block.type == "else_block"
    val isClose = block.type in setOf("if_close", "for_loop_close", "while_loop_close", "wait_close")
    val bracketSymbol = when {
        isElse  -> "} {"
        isClose -> "}"
        else    -> "{"
    }
    var showContextMenu by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize()
            .padding(start = indentStart)
            .alpha(if (block.enabled) 1f else 0.45f)
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { showContextMenu = true }
                )
            },
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Surface2)
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(2.dp).background(accent))
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(bracketSymbol, color = accent, fontSize = 22.sp,
                    fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(end = 10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(categoryIcon(block.category), null, tint = accent, modifier = Modifier.size(14.dp))
                        Text(block.displayName, color = TextPrim, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        if (!block.enabled && isOpen) {
                            Box(
                                Modifier.clip(RoundedCornerShape(4.dp)).background(Danger.copy(alpha = 0.18f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text("ВЫКЛ", color = Danger, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (!isClose && !isElse) {
                        Text(block.description, color = TextSec, fontSize = 11.sp)
                    }
                }
                SmallBtn(Icons.Default.KeyboardArrowUp, enabled = canMoveUp, onClick = onMoveUp)
                SmallBtn(Icons.Default.KeyboardArrowDown, enabled = canMoveDown, onClick = onMoveDown)
                if (isOpen) {
                    SmallBtn(
                        if (collapsed) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        tint = accent.copy(alpha = 0.7f),
                        onClick = onToggleCollapse
                    )
                }
                SmallBtn(Icons.Default.DeleteOutline, tint = Danger.copy(0.7f), onClick = onRemove)
            }
            if (isOpen && !collapsed && block.params.isNotEmpty()) {
                HorizontalDivider(color = Surface3, modifier = Modifier.padding(horizontal = 12.dp))
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    BlockParamContent(block = block, variables = variables,
                        customFunctions = customFunctions,
                        onParamChange = onParamChange, onOpenExpr = onOpenExpr)
                }
            }
        }
    }

    if (showContextMenu) {
        AlertDialog(
            onDismissRequest = { showContextMenu = false },
            containerColor = Surface2,
            title = { Text("Действия с блоком №${index + 1}", color = TextPrim, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isOpen) {
                        Button(
                            onClick = { onToggleEnabled(); showContextMenu = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = if (block.enabled) Color(0xFF4B5563) else Success)
                        ) {
                            Icon(if (block.enabled) Icons.AutoMirrored.Filled.Comment else Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (block.enabled) "Отключить блок целиком (с телом)" else "Включить блок")
                        }
                    }
                    if (onDuplicate != null) {
                        Button(
                            onClick = { onDuplicate(); showContextMenu = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) {
                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Дублировать блок")
                        }
                    }
                    if (onCopyBlock != null) {
                        Button(
                            onClick = { onCopyBlock(); showContextMenu = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2F3E))
                        ) {
                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Копировать блок")
                        }
                    }
                    if (onSendToBackpack != null) {
                        Button(
                            onClick = { onSendToBackpack(); showContextMenu = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF472B6).copy(alpha = 0.85f))
                        ) {
                            Icon(Icons.Default.Backpack, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Отправить в рюкзак")
                        }
                    }
                    if (total > 1 && onMoveTo != null) {
                        Button(
                            onClick = { showContextMenu = false; showMoveDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E384D))
                        ) {
                            Icon(Icons.Default.SwapVert, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Переместить блок (над / под)...")
                        }
                    }
                    Button(
                        onClick = { onRemove(); showContextMenu = false },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Danger)
                    ) {
                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Удалить блок")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showContextMenu = false }) {
                    Text("Отмена", color = TextSec)
                }
            }
        )
    }

    if (showMoveDialog && onMoveTo != null) {
        MoveBlockDialog(
            currentIndex = index,
            totalBlocks = total,
            onDismiss = { showMoveDialog = false },
            onMove = onMoveTo
        )
    }
}
