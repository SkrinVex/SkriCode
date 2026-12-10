package su.SkrinVex.SkriCode.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import su.SkrinVex.SkriCode.block.*
import su.SkrinVex.SkriCode.data.ProjectVar
import su.SkrinVex.SkriCode.data.Script
import su.SkrinVex.SkriCode.ui.theme.*

@Composable
internal fun RotateModeToggle(value: String, onChange: (String) -> Unit) {
    Column {
        Text("Режим вращения", color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Surface3)) {
            listOf("instant" to "Установить", "step" to "Добавить").forEach { (mode, label) ->
                val active = value == mode
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (active) Accent.copy(0.2f) else Color.Transparent)
                        .border(if (active) 1.dp else 0.dp, if (active) Accent else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { onChange(mode) }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (active) Accent else TextSec, fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
internal fun TriggerToggle(value: String, onChange: (String) -> Unit) {
    Column {
        Text("Триггер сохранения", color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Surface3)
        ) {
            listOf("keyboard" to "Клавиатура (Enter)", "button" to "По кнопке на сцене").forEach { (v, label) ->
                val active = value == v
                Box(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) Accent.copy(0.2f) else Color.Transparent)
                        .border(if (active) 1.dp else 0.dp, if (active) Accent else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { onChange(v) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (active) Accent else TextSec, fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
internal fun BoolToggle(param: BlockParam, onChange: (String) -> Unit) {
    val isTrue = param.value == "true"
    Column {
        Text(param.label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Surface3)
        ) {
            listOf("false" to "Нет", "true" to "Да").forEach { (v, label) ->
                val active = param.value == v
                Box(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) Accent.copy(0.2f) else Color.Transparent)
                        .border(if (active) 1.dp else 0.dp, if (active) Accent else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { onChange(v) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (active) Accent else TextSec, fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
internal fun EncryptToggle(param: BlockParam, onChange: (String) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val isEncrypt = param.value == "true"
    val hasKey = su.SkrinVex.SkriCode.engine.SaveCrypto.hasKey(ctx, su.SkrinVex.SkriCode.engine.SimEngine.projectName)
    var showKeyVault by remember { mutableStateOf(false) }

    Column {
        Text(param.label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Surface3)
        ) {
            listOf("false" to "Без шифрования", "true" to "Шифровать").forEach { (v, label) ->
                val active = param.value == v
                Box(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active && v == "true") Success.copy(0.15f) else if (active) Accent.copy(0.1f) else Color.Transparent)
                        .border(if (active) 1.dp else 0.dp, if (active && v == "true") Success.copy(0.6f) else if (active) Accent else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { onChange(v) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (active && v == "true") Success else if (active) Accent else TextSec,
                        fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        if (isEncrypt && !hasKey) {
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(Warning.copy(0.1f))
                    .border(1.dp, Warning.copy(0.4f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Warning, null, tint = Warning, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ключ шифрования не задан", color = Warning, fontSize = 11.sp, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = { showKeyVault = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) { Text("Добавить", color = Warning, fontSize = 11.sp) }
            }
        }
    }

    if (showKeyVault) {
        KeyVaultScreen(
            currentProjectName = su.SkrinVex.SkriCode.engine.SimEngine.projectName,
            onDismiss = { showKeyVault = false }
        )
    }
}

@Composable
internal fun MoveModeToggle(value: String, onChange: (String) -> Unit) {
    val isStep = value == "step"
    Column {
        Text("Режим перемещения", color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Surface3),
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            listOf("instant" to "Моментальный", "step" to "Шаг").forEach { (mode, label) ->
                val active = value == mode
                Box(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) Accent.copy(0.2f) else Color.Transparent)
                        .border(if (active) 1.dp else 0.dp, if (active) Accent else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { onChange(mode) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (active) Accent else TextSec, fontSize = 13.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        val hint = if (isStep)
            "Шаг: каждый раз прибавляет X/Y к текущей позиции"
        else
            "Моментальный: перемещает объект точно в указанную позицию"
        Text(hint, color = TextSec.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
internal fun OperatorSelector(param: BlockParam, onChange: (String) -> Unit) {
    val operators = listOf(
        "==" to "равно",
        "!=" to "не равно", 
        ">" to "больше",
        "<" to "меньше",
        ">=" to "больше или равно",
        "<=" to "меньше или равно"
    )
    
    Column {
        Text(param.label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            operators.forEach { (op, label) ->
                val active = param.value == op
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) Accent.copy(0.2f) else Surface3)
                        .border(if (active) 1.dp else 0.dp, if (active) Accent else Color.Transparent, RoundedCornerShape(6.dp))
                        .clickable { onChange(op) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(op, color = if (active) Accent else TextSec, fontSize = 13.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        if (param.hint.isNotBlank()) {
            Text(param.hint, color = TextSec.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
internal fun ObjectNameChip(param: BlockParam, variables: List<ProjectVar>, onClick: () -> Unit) {
    Column {
        Text(param.label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(Surface3)
                .border(1.dp, Accent.copy(0.3f), RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val icon = when {
                param.value.startsWith("#") -> Icons.Default.Tag
                param.value.startsWith("{") && param.value.endsWith("}") -> Icons.Default.DataObject
                variables.any { it.name == param.value } -> Icons.Default.DataObject
                else -> Icons.Default.TextFields
            }
            val iconColor = when {
                param.value.startsWith("#") -> Color(0xFFFF6B6B)
                param.value.startsWith("{") && param.value.endsWith("}") -> Warning
                variables.any { it.name == param.value } -> Warning
                else -> Accent
            }
            Icon(icon, null, tint = iconColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                param.value.ifBlank { param.hint },
                color = if (param.value.isBlank()) TextSec else TextPrim,
                fontSize = 14.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.Edit, null, tint = TextSec, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
internal fun ExprChip(param: BlockParam, variables: List<ProjectVar>, onClick: () -> Unit) {
    val isVar = variables.any { "{${it.name}}" == param.value || it.name == param.value }
    Column {
        Text(param.label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(Surface3)
                .border(1.dp, if (isVar) Warning.copy(0.5f) else Accent.copy(0.2f), RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isVar) {
                Icon(Icons.Default.DataObject, null, tint = Warning, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                param.value.ifBlank { param.hint },
                color = if (param.value.isBlank()) TextSec else TextPrim,
                fontSize = 14.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.Edit, null, tint = TextSec, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
internal fun VarNameChip(value: String, label: String, variables: List<ProjectVar> = emptyList(), onClick: () -> Unit) {
    val clean = value.removePrefix("{").removeSuffix("}").trim()
    val isVar = variables.any { it.name == clean } || clean.isNotBlank()

    Column {
        Text(label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(Surface3)
                .border(1.dp, if (isVar) Warning.copy(0.5f) else Accent.copy(0.4f), RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.DataObject, null, tint = Warning, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (clean.isBlank()) "Нажми чтобы выбрать переменную" else "{$clean}",
                color = if (clean.isBlank()) TextSec else TextPrim,
                fontSize = 14.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.ArrowDropDown, null, tint = TextSec, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun TagNameChip(value: String, label: String, onClick: () -> Unit) {
    Column {
        Text(label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(Surface3)
                .border(1.dp, Color(0xFFFF6B6B).copy(0.4f), RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Tag, null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            val cleanValue = value.trim().trimStart('#')
            Text(
                if (cleanValue.isBlank()) "Нажми чтобы выбрать тег" else "#$cleanValue",
                color = if (cleanValue.isBlank()) TextSec else TextPrim,
                fontSize = 14.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.ArrowDropDown, null, tint = TextSec, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun TableNameChip(value: String, label: String, onClick: () -> Unit) {
    val tableColor = Color(0xFF34D399)
    val clean = value.removePrefix("[").removeSuffix("]").removePrefix("{").removeSuffix("}").trim()
    Column {
        Text(label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(Surface3)
                .border(1.dp, tableColor.copy(0.4f), RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.TableChart, null, tint = tableColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (clean.isBlank()) "Нажми чтобы выбрать таблицу" else "[$clean]",
                color = if (clean.isBlank()) TextSec else tableColor,
                fontSize = 14.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.ArrowDropDown, null, tint = TextSec, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun ColorField(param: BlockParam, onChange: (String) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    val color = runCatching {
        val c = param.value.trim().trimStart('#').toLong(16)
        if (param.value.trim().trimStart('#').length == 6) Color(0xFF000000 or c) else Color(c)
    }.getOrElse { Color(0xFF4F8EF7) }

    Column {
        Text(param.label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(Surface3)
                .border(1.dp, Accent.copy(0.2f), RoundedCornerShape(8.dp))
                .clickable { showPicker = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).background(color)
                .border(1.dp, Color.White.copy(0.3f), RoundedCornerShape(6.dp)))
            Text(param.value.ifBlank { "#4F8EF7" }, color = TextPrim,
                fontSize = 14.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
            Icon(Icons.Default.Colorize, null, tint = TextSec, modifier = Modifier.size(16.dp))
        }
    }

    if (showPicker) {
        ColorPickerDialog(
            initial = param.value,
            onConfirm = { hex -> onChange(hex); showPicker = false },
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
internal fun DirectInputField(param: BlockParam, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = param.value, onValueChange = onChange,
        label = { Text(param.label, fontSize = 12.sp) },
        placeholder = { Text(param.hint, fontSize = 12.sp, color = TextSec) },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent, unfocusedBorderColor = Surface3,
            focusedLabelColor = Accent, unfocusedLabelColor = TextSec,
            focusedTextColor = TextPrim, unfocusedTextColor = TextPrim, cursorColor = Accent
        ),
        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
    )
}

@Composable
internal fun SmallBtn(icon: ImageVector, onClick: () -> Unit, enabled: Boolean = true, tint: Color = TextSec) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(32.dp)) {
        Icon(icon, null, tint = if (enabled) tint else tint.copy(alpha = 0.25f), modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun SceneChip(param: BlockParam, sceneNames: List<String>, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(param.label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Surface3)
                    .border(1.dp, Accent.copy(0.3f), RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Layers, null, tint = Accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    param.value.ifBlank { "Выбрать сцену..." },
                    color = if (param.value.isBlank()) TextSec else TextPrim,
                    fontSize = 13.sp, modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.ArrowDropDown, null, tint = TextSec, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Surface2)
            ) {
                sceneNames.forEach { name ->
                    DropdownMenuItem(
                        text = { Text(name, color = if (name == param.value) Accent else TextPrim, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Layers, null, tint = if (name == param.value) Accent else TextSec, modifier = Modifier.size(16.dp)) },
                        onClick = { onChange(name); expanded = false }
                    )
                }
                if (sceneNames.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("Нет сцен", color = TextSec, fontSize = 13.sp) },
                        onClick = { expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
internal fun FunctionChip(
    param: BlockParam,
    customFunctions: List<Script>,
    onChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val funcColor = Color(0xFFA855F7)
    Column {
        Text(param.label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Surface3)
                    .border(1.dp, funcColor.copy(0.4f), RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Functions, null, tint = funcColor, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    param.value.ifBlank { "Выбрать функцию..." },
                    color = if (param.value.isBlank()) TextSec else TextPrim,
                    fontSize = 13.sp, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Default.ArrowDropDown, null, tint = TextSec, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Surface2)
            ) {
                customFunctions.forEach { func ->
                    val paramNames = func.functionParams?.takeIf { it.isNotEmpty() }
                        ?: func.eventTarget.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val sig = if (paramNames.isNotEmpty()) "(${paramNames.joinToString(", ")})" else "()"
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(func.name, color = if (func.name == param.value) funcColor else TextPrim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(sig, color = TextSec, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.Functions, null, tint = if (func.name == param.value) funcColor else TextSec, modifier = Modifier.size(16.dp)) },
                        onClick = { onChange(func.name); expanded = false }
                    )
                }
                if (customFunctions.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("Нет созданных функций (создай скрипт-функцию)", color = TextSec, fontSize = 12.sp) },
                        onClick = { expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
internal fun SpriteChip(param: BlockParam, spriteNames: List<String>, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(param.label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Surface3)
                    .border(1.dp, su.SkrinVex.SkriCode.ui.theme.Warning.copy(0.4f), RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Image, null, tint = su.SkrinVex.SkriCode.ui.theme.Warning, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    param.value.ifBlank { "Выбрать спрайт..." },
                    color = if (param.value.isBlank()) TextSec else TextPrim,
                    fontSize = 13.sp, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Default.ArrowDropDown, null, tint = TextSec, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Surface2)
            ) {
                spriteNames.forEach { name ->
                    DropdownMenuItem(
                        text = { Text(name, color = if (name == param.value) su.SkrinVex.SkriCode.ui.theme.Warning else TextPrim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Image, null, tint = if (name == param.value) su.SkrinVex.SkriCode.ui.theme.Warning else TextSec, modifier = Modifier.size(16.dp)) },
                        onClick = { onChange(name); expanded = false }
                    )
                }
                if (spriteNames.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("Нет спрайтов в проекте", color = TextSec, fontSize = 13.sp) },
                        onClick = { expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
internal fun SoundChip(param: BlockParam, soundNames: List<String>, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(param.label, color = TextSec, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Surface3)
                    .border(1.dp, Color(0xFFE879F9).copy(0.4f), RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.MusicNote, null, tint = Color(0xFFE879F9), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    param.value.ifBlank { "Выбрать звук..." },
                    color = if (param.value.isBlank()) TextSec else TextPrim,
                    fontSize = 13.sp, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Default.ArrowDropDown, null, tint = TextSec, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Surface2)
            ) {
                soundNames.forEach { name ->
                    DropdownMenuItem(
                        text = { Text(name, color = if (name == param.value) Color(0xFFE879F9) else TextPrim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.MusicNote, null, tint = if (name == param.value) Color(0xFFE879F9) else TextSec, modifier = Modifier.size(16.dp)) },
                        onClick = { onChange(name); expanded = false }
                    )
                }
                if (soundNames.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("Нет звуков в проекте", color = TextSec, fontSize = 13.sp) },
                        onClick = { expanded = false }
                    )
                }
            }
        }
    }
}
