package su.SkrinVex.SkriCode.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import su.SkrinVex.SkriCode.block.*
import su.SkrinVex.SkriCode.data.ProjectVar
import su.SkrinVex.SkriCode.data.ProjectTag
import su.SkrinVex.SkriCode.data.Script
import su.SkrinVex.SkriCode.data.ScriptEvent
import su.SkrinVex.SkriCode.ui.theme.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ScriptTabsRow(
    scripts: List<Script>,
    activeId: String,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onLongPress: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        scripts.forEach { script ->
            val isActive = script.id == activeId
            val itemColor = if (script.event == ScriptEvent.FUNCTION) Color(0xFFA855F7) else Accent
            Box(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isActive) itemColor.copy(alpha = 0.2f) else Surface3)
                    .border(1.dp, if (isActive) itemColor else Color.Transparent, RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = { onSelect(script.id) },
                        onLongClick = { onLongPress(script.id) }
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        eventIcon(script.event), null,
                        tint = if (isActive) itemColor else TextSec,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(script.name, color = if (isActive) itemColor else TextSec,
                        fontSize = 13.sp, fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        // Кнопка добавить скрипт
        IconButton(onClick = onAdd, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Add, "Новый скрипт", tint = TextSec, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun ScriptEventHeader(script: Script, variables: List<ProjectVar>, tags: List<ProjectTag>, onChangeEvent: (ScriptEvent, String) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Surface2)
            .clickable { showDialog = true }.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(eventIcon(script.event), null, tint = if (script.event == ScriptEvent.FUNCTION) Color(0xFFA855F7) else Accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            val titleColor = if (script.event == ScriptEvent.FUNCTION) Color(0xFFA855F7) else Accent
            val titleText = if (script.event == ScriptEvent.FUNCTION) "Функция: ${script.name}" else script.event.label
            Text(titleText, color = titleColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            if (script.event == ScriptEvent.FUNCTION) {
                val paramsStr = script.functionParams?.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: script.eventTarget
                Text(
                    if (paramsStr.isNotBlank()) "Параметры: ($paramsStr)" else "Без параметров (нажми для настройки)",
                    color = TextSec, fontSize = 11.sp
                )
            } else if (script.event != ScriptEvent.ON_START && script.eventTarget.isNotBlank()) {
                Text(
                    if (script.eventTarget.startsWith("#")) "Тег: ${script.eventTarget}"
                    else "Объект: ${script.eventTarget}",
                    color = TextSec, fontSize = 11.sp
                )
            }
        }
        Icon(Icons.Default.Edit, null, tint = TextSec, modifier = Modifier.size(14.dp))
    }

    if (showDialog) {
        EventPickerDialog(
            current = script.event,
            currentTarget = script.eventTarget,
            variables = variables,
            tags = tags,
            onConfirm = { event, target -> onChangeEvent(event, target); showDialog = false },
            onDismiss = { showDialog = false }
        )
    }
}

@Composable
internal fun EventPickerDialog(
    current: ScriptEvent,
    currentTarget: String,
    variables: List<ProjectVar>,
    tags: List<ProjectTag>,
    onConfirm: (ScriptEvent, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(current) }
    var target by remember { mutableStateOf(currentTarget) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        title = { Text("Событие / тип скрипта", color = TextPrim) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScriptEvent.entries.forEach { event ->
                    val isFunc = event == ScriptEvent.FUNCTION
                    val activeColor = if (isFunc) Color(0xFFA855F7) else Accent
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(if (selected == event) activeColor.copy(0.15f) else Surface3)
                            .clickable { selected = event }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(eventIcon(event), null, tint = if (selected == event) activeColor else TextSec,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(event.label, color = if (selected == event) activeColor else TextPrim, fontSize = 14.sp)
                    }
                }
                if (selected == ScriptEvent.FUNCTION) {
                    HorizontalDivider(color = Surface3)
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it },
                        label = { Text("Параметры функции") },
                        placeholder = { Text("a, b или target, amount", color = TextSec) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFA855F7), focusedLabelColor = Color(0xFFA855F7),
                            cursorColor = Color(0xFFA855F7), focusedTextColor = TextPrim, unfocusedTextColor = TextPrim
                        )
                    )
                    Text("Параметры (через запятую) будут доступны внутри функции как переменные", color = TextSec, fontSize = 11.sp)
                } else if (selected != ScriptEvent.ON_START) {
                    HorizontalDivider(color = Surface3)
                    // Поле ввода имени объекта
                    OutlinedTextField(
                        value = if (target.startsWith("#")) "" else target,
                        onValueChange = { target = it },
                        label = { Text("Имя объекта") },
                        placeholder = { Text("rect1", color = TextSec) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Accent, focusedLabelColor = Accent,
                            cursorColor = Accent, focusedTextColor = TextPrim, unfocusedTextColor = TextPrim
                        )
                    )
                    // Список тегов
                    if (tags.isNotEmpty()) {
                        Text("или выбери тег:", color = TextSec, fontSize = 11.sp)
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            tags.forEach { tag ->
                                val tagVal = "#${tag.name}"
                                val active = target == tagVal
                                Box(
                                    Modifier.clip(RoundedCornerShape(6.dp))
                                        .background(if (active) Color(0xFFFF6B6B).copy(0.2f) else Surface3)
                                        .border(1.dp, if (active) Color(0xFFFF6B6B) else Color.Transparent, RoundedCornerShape(6.dp))
                                        .clickable { target = if (active) "" else tagVal }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("#${tag.name}", color = if (active) Color(0xFFFF6B6B) else TextSec, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                    // Показываем что выбрано
                    if (target.isNotBlank()) {
                        Text(
                            "Выбрано: $target",
                            color = Accent, fontSize = 11.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selected, target) },
                colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                Text("OK", color = Navy900)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = TextSec) } }
    )
}

@Composable
internal fun ScriptMenuDialog(script: Script, onRename: (String) -> Unit, onDelete: () -> Unit, onCopy: () -> Unit, onSendToBackpack: (() -> Unit)? = null, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(script.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        title = { Text("Скрипт", color = TextPrim) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Название") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent, focusedLabelColor = Accent,
                        cursorColor = Accent, focusedTextColor = TextPrim, unfocusedTextColor = TextPrim
                    )
                )
                TextButton(onClick = { onCopy(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.ContentCopy, null, tint = Accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Копировать скрипт", color = Accent)
                }
                if (onSendToBackpack != null) {
                    TextButton(onClick = { onSendToBackpack(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Backpack, null, tint = Color(0xFFF472B6), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Отправить в рюкзак", color = Color(0xFFF472B6))
                    }
                }
                TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.DeleteOutline, null, tint = Danger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Удалить скрипт", color = Danger)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onRename(name.ifBlank { script.name }) },
                colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                Text("Сохранить", color = Navy900)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = TextSec) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScriptManagerSheet(
    scripts: List<Script>,
    activeId: String,
    onSelect: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onCopy: (Script) -> Unit,
    onSendToBackpack: (Script) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var menuScriptId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(scripts, query) {
        if (query.isBlank()) scripts else scripts.filter { it.name.contains(query, ignoreCase = true) }
    }
    val events = filtered.filter { it.event != ScriptEvent.FUNCTION }
    val functions = filtered.filter { it.event == ScriptEvent.FUNCTION }

    ModalBottomSheet(
        onDismissRequest = onDismiss, containerColor = Surface1,
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Surface3))
            }
        }
    ) {
        Column(Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Все скрипты (${scripts.size})", color = TextPrim, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                    modifier = Modifier.weight(1f))
                IconButton(onClick = onAdd) { Icon(Icons.Default.Add, "Новый скрипт", tint = Accent) }
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Поиск по названию...", color = TextSec) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = TextSec) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent, unfocusedBorderColor = Surface3,
                    focusedTextColor = TextPrim, unfocusedTextColor = TextPrim, cursorColor = Accent
                )
            )
            LazyColumn(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (events.isNotEmpty()) {
                    item(key = "hdr_events") { ScriptGroupLabel("События (${events.size})") }
                    items(events, key = { it.id }) { script ->
                        ScriptManagerRow(script, script.id == activeId,
                            onClick = { onSelect(script.id) },
                            onMenu = { menuScriptId = script.id })
                    }
                }
                if (functions.isNotEmpty()) {
                    item(key = "hdr_functions") { ScriptGroupLabel("Функции (${functions.size})") }
                    items(functions, key = { it.id }) { script ->
                        ScriptManagerRow(script, script.id == activeId,
                            onClick = { onSelect(script.id) },
                            onMenu = { menuScriptId = script.id })
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Text("Ничего не найдено", color = TextSec, fontSize = 13.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(24.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    menuScriptId?.let { id ->
        val script = scripts.find { it.id == id }
        if (script != null) {
            ScriptMenuDialog(
                script = script,
                onRename = { name -> onRename(id, name); menuScriptId = null },
                onDelete = { onDelete(id); menuScriptId = null },
                onCopy = { onCopy(script) },
                onSendToBackpack = { onSendToBackpack(script) },
                onDismiss = { menuScriptId = null }
            )
        }
    }
}

@Composable
internal fun ScriptGroupLabel(text: String) {
    Text(text, color = TextSec, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
}

@Composable
internal fun ScriptManagerRow(script: Script, isActive: Boolean, onClick: () -> Unit, onMenu: () -> Unit) {
    val itemColor = if (script.event == ScriptEvent.FUNCTION) Color(0xFFA855F7) else Accent
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isActive) itemColor.copy(alpha = 0.14f) else Surface2)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(eventIcon(script.event), null, tint = itemColor, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(script.name, color = TextPrim, fontSize = 14.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal)
            val subtitle = when {
                script.event == ScriptEvent.FUNCTION -> {
                    val params = script.functionParams?.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: script.eventTarget
                    if (params.isNotBlank()) "Функция ($params)" else "Функция"
                }
                script.eventTarget.isNotBlank() -> "${script.event.label} · ${script.eventTarget}"
                else -> script.event.label
            }
            Text(subtitle, color = TextSec, fontSize = 11.sp)
        }
        IconButton(onClick = onMenu, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.MoreVert, "Действия", tint = TextSec, modifier = Modifier.size(18.dp))
        }
    }
}
