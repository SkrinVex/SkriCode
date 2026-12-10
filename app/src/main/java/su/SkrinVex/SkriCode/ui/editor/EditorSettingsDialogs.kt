package su.SkrinVex.SkriCode.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import su.SkrinVex.SkriCode.block.*
import su.SkrinVex.SkriCode.ui.theme.*

@Composable
internal fun SimSettingsDialog(onDismiss: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var debugMode by remember { mutableStateOf(ThemeManager.debugMode) }
    var showObjectsInPicker by remember { mutableStateOf(ThemeManager.showObjectsInPicker) }
    var showHitboxes by remember { mutableStateOf(ThemeManager.showHitboxes) }
    var showKeyVault by remember { mutableStateOf(false) }

    @Composable
    fun SettingRow(title: String, subtitle: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Surface3)
                .clickable { onToggle(!checked) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = TextPrim, fontSize = 14.sp)
                Text(subtitle, color = TextSec, fontSize = 12.sp)
            }
            Switch(checked = checked, onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(checkedThumbColor = Navy900, checkedTrackColor = Accent))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        icon = { Icon(Icons.Default.Settings, null, tint = Accent) },
        title = { Text("Настройки симуляции", color = TextPrim) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingRow("Режим отладки", "Сетка, логи, кнопка закрытия", debugMode) { debugMode = it }
                SettingRow("Объекты в позиционировщике", "Показывать все объекты при перемещении", showObjectsInPicker) { showObjectsInPicker = it }
                SettingRow("Показать хитбоксы", "Отображать хитбоксы объектов в симуляции", showHitboxes) { showHitboxes = it }

                val hasKey = su.SkrinVex.SkriCode.engine.SaveCrypto.hasKey(ctx, su.SkrinVex.SkriCode.engine.SimEngine.projectName)
                OutlinedButton(
                    onClick = { showKeyVault = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = if (hasKey) Success else Warning),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (hasKey) Success.copy(0.5f) else Warning.copy(0.5f))
                ) {
                    Icon(Icons.Default.Key, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (hasKey) "Хранилище ключей (ключ задан)" else "Хранилище ключей (ключ не задан)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    ThemeManager.setDebugMode(ctx, debugMode)
                    ThemeManager.setShowObjectsInPicker(ctx, showObjectsInPicker)
                    ThemeManager.setShowHitboxes(ctx, showHitboxes)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) { Text("OK", color = Navy900) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = TextSec) } }
    )

    if (showKeyVault) {
        KeyVaultScreen(
            currentProjectName = su.SkrinVex.SkriCode.engine.SimEngine.projectName,
            onDismiss = { showKeyVault = false }
        )
    }
}

@Composable
fun ProjectSettingsDialog(
    orientation: su.SkrinVex.SkriCode.data.ProjectOrientation,
    onOrientationChange: (su.SkrinVex.SkriCode.data.ProjectOrientation) -> Unit,
    packageName: String = "",
    onPackageNameChange: (String) -> Unit = {},
    onDismiss: () -> Unit,
    vm: EditorViewModel? = null,
    projectName: String = ""
) {
    var showBuildSettings by remember { mutableStateOf(false) }
    var showLogSettings by remember { mutableStateOf(false) }

    if (showBuildSettings && vm != null) {
        ApkBuildSettingsDialog(vm = vm, projectName = projectName, onDismiss = { showBuildSettings = false })
        return
    }
    if (showLogSettings && vm != null) {
        LogSettingsDialog(vm = vm, onDismiss = { showLogSettings = false })
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        icon = { Icon(Icons.Default.Tune, null, tint = Accent) },
        title = { Text("Настройки проекта", color = TextPrim) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Ориентация экрана", color = TextSec, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    su.SkrinVex.SkriCode.data.ProjectOrientation.entries.forEach { o ->
                        val selected = orientation == o
                        val label = if (o == su.SkrinVex.SkriCode.data.ProjectOrientation.PORTRAIT) "Портретная" else "Ландшафтная"
                        val icon = if (o == su.SkrinVex.SkriCode.data.ProjectOrientation.PORTRAIT) Icons.Default.StayCurrentPortrait else Icons.Default.StayCurrentLandscape
                        FilterChip(
                            selected = selected,
                            onClick = { onOrientationChange(o) },
                            label = { Text(label, fontSize = 13.sp) },
                            leadingIcon = { Icon(icon, null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Accent.copy(alpha = 0.2f),
                                selectedLabelColor = Accent,
                                selectedLeadingIconColor = Accent
                            )
                        )
                    }
                }
                if (vm != null) {
                    OutlinedButton(
                        onClick = { showBuildSettings = true },
                        modifier = Modifier.fillMaxWidth(),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Success.copy(0.5f))
                    ) {
                        Icon(Icons.Default.Android, null, tint = Success, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Настройки сборки APK", color = Success)
                    }
                    OutlinedButton(
                        onClick = { showLogSettings = true },
                        modifier = Modifier.fillMaxWidth(),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Accent.copy(0.5f))
                    ) {
                        Icon(Icons.Default.Description, null, tint = Accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Настройки логов", color = Accent)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                Text("Готово", color = Navy900)
            }
        }
    )
}

@Composable
internal fun ApkBuildSettingsDialog(
    vm: EditorViewModel,
    projectName: String,
    onDismiss: () -> Unit
) {
    val state by vm.state.collectAsState()
    val packageName = state.packageName
    val appLabel = state.appLabel
    val versionName = state.versionName
    val versionCode = state.versionCode
    val iconFileName = state.iconFileName
    val sprites = state.sprites

    var pkgField by remember(packageName) { mutableStateOf(packageName) }
    var labelField by remember(appLabel) { mutableStateOf(appLabel) }
    var verNameField by remember(versionName) { mutableStateOf(versionName) }
    var verCodeField by remember(versionCode) { mutableStateOf(versionCode.toString()) }
    var showIconPicker by remember { mutableStateOf(false) }

    val pkgValid = pkgField.isBlank() || isValidPackageName(pkgField)
    val verCodeInt = verCodeField.toIntOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        icon = { Icon(Icons.Default.Android, null, tint = Success) },
        title = { Text("Настройки сборки APK", color = TextPrim) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Имя пакета
                OutlinedTextField(
                    value = pkgField,
                    onValueChange = { pkgField = it; vm.setPackageName(it) },
                    label = { Text("Имя пакета") },
                    placeholder = { Text("com.example.mygame", color = TextSec) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = pkgField.isNotBlank() && (!pkgValid || pkgField.startsWith("su.SkrinVex", ignoreCase = true)),
                    supportingText = {
                        when {
                            pkgField.startsWith("su.SkrinVex", ignoreCase = true) -> 
                                Text("Еба ты гений, так нельзя", color = Danger, fontSize = 11.sp)
                            pkgField.isNotBlank() && !pkgValid -> 
                                Text("Формат: com.example.app или su.myname.game", color = Danger, fontSize = 11.sp)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent, focusedLabelColor = Accent,
                        cursorColor = Accent, focusedTextColor = TextPrim, unfocusedTextColor = TextPrim
                    )
                )
                // Название приложения
                OutlinedTextField(
                    value = labelField,
                    onValueChange = { labelField = it; vm.setAppLabel(it) },
                    label = { Text("Название приложения") },
                    placeholder = { Text(projectName, color = TextSec) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent, focusedLabelColor = Accent,
                        cursorColor = Accent, focusedTextColor = TextPrim, unfocusedTextColor = TextPrim
                    )
                )
                // Версия и код версии
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = verNameField,
                        onValueChange = { verNameField = it; vm.setVersionName(it) },
                        label = { Text("Версия") },
                        placeholder = { Text("1.0", color = TextSec) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Accent, focusedLabelColor = Accent,
                            cursorColor = Accent, focusedTextColor = TextPrim, unfocusedTextColor = TextPrim
                        )
                    )
                    OutlinedTextField(
                        value = verCodeField,
                        onValueChange = { v ->
                            verCodeField = v
                            v.toIntOrNull()?.let { vm.setVersionCode(it) }
                        },
                        label = { Text("Код версии") },
                        placeholder = { Text("1", color = TextSec) },
                        singleLine = true,
                        isError = verCodeInt == null && verCodeField.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Accent, focusedLabelColor = Accent,
                            cursorColor = Accent, focusedTextColor = TextPrim, unfocusedTextColor = TextPrim
                        )
                    )
                }
                // Иконка
                Text("Иконка приложения", color = TextSec, fontSize = 13.sp)
                if (sprites.isEmpty()) {
                    Text("Добавьте спрайты в проект чтобы выбрать иконку", color = TextSec, fontSize = 12.sp)
                } else {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(Surface3).clickable { showIconPicker = true }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Image, null, tint = if (iconFileName.isBlank()) TextSec else Accent, modifier = Modifier.size(20.dp))
                        Text(
                            if (iconFileName.isBlank()) "По умолчанию (иконка SkriCode)" else iconFileName,
                            color = if (iconFileName.isBlank()) TextSec else TextPrim,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Default.ChevronRight, null, tint = TextSec, modifier = Modifier.size(16.dp))
                    }
                }
                // Подсказка про подпись
                Text(
                    "⚠ Тестовая подпись — для публикации нужна собственная подпись.",
                    color = Warning, fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            val isForbiddenPackage = pkgField.equals("su.SkrinVex.SkriCode", ignoreCase = true) ||
                                     pkgField.startsWith("su.SkrinVex", ignoreCase = true)
            Button(
                onClick = onDismiss,
                enabled = !isForbiddenPackage && (pkgField.isBlank() || pkgValid) && (verCodeInt != null),
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) {
                Text("Готово", color = Navy900)
            }
        }
    )

    if (showIconPicker) {
        AlertDialog(
            onDismissRequest = { showIconPicker = false },
            containerColor = Surface2,
            title = { Text("Выбрать иконку", color = TextPrim) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Вариант "по умолчанию"
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(if (iconFileName.isBlank()) Accent.copy(0.15f) else Surface3)
                            .clickable { vm.setIconFileName(""); showIconPicker = false }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Android, null, tint = if (iconFileName.isBlank()) Accent else TextSec, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("По умолчанию", color = if (iconFileName.isBlank()) Accent else TextPrim, fontSize = 14.sp)
                    }
                    sprites.take(10).forEach { sprite ->
                        val selected = iconFileName == sprite.fileName
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Accent.copy(0.15f) else Surface3)
                                .clickable { vm.setIconFileName(sprite.fileName); showIconPicker = false }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Image, null, tint = if (selected) Accent else TextSec, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(sprite.name, color = if (selected) Accent else TextPrim, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            if (selected) Icon(Icons.Default.Check, null, tint = Accent, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showIconPicker = false }) { Text("Отмена", color = TextSec) }
            }
        )
    }
}

@Composable
internal fun LogSettingsDialog(vm: EditorViewModel, onDismiss: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val state by vm.state.collectAsState()
    val dirPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            ctx.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            vm.setLogDir(uri.toString())
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        icon = { Icon(Icons.Default.Description, null, tint = Accent) },
        title = { Text("Настройки логов", color = TextPrim) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Surface3)
                        .clickable { vm.setEnableLogFile(!state.enableLogFile) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Записывать логи в файл", color = TextPrim, fontSize = 14.sp)
                        Text("Сохранять логи симуляции на устройство", color = TextSec, fontSize = 12.sp)
                    }
                    Switch(
                        checked = state.enableLogFile,
                        onCheckedChange = { vm.setEnableLogFile(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Navy900, checkedTrackColor = Accent)
                    )
                }
                if (state.enableLogFile) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(Surface3)
                            .clickable { dirPicker.launch(
                                if (state.logDir.isNotBlank())
                                    runCatching { android.net.Uri.parse(state.logDir) }.getOrNull()
                                else null
                            ) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, null,
                            tint = if (state.logDir.isBlank()) TextSec else Accent,
                            modifier = Modifier.size(20.dp))
                        Text(
                            if (state.logDir.isBlank()) "Выбрать папку для логов..."
                            else androidx.documentfile.provider.DocumentFile
                                .fromTreeUri(ctx, android.net.Uri.parse(state.logDir))
                                ?.name ?: state.logDir,
                            color = if (state.logDir.isBlank()) TextSec else TextPrim,
                            fontSize = 13.sp, modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Default.ChevronRight, null, tint = TextSec, modifier = Modifier.size(16.dp))
                    }
                    if (state.logDir.isNotBlank()) {
                        TextButton(
                            onClick = { vm.setLogDir("") },
                            contentPadding = PaddingValues(0.dp)
                        ) { Text("Сбросить папку", color = Danger, fontSize = 12.sp) }
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Surface3)
                            .clickable { vm.setClearLogsOnStart(!state.clearLogsOnStart) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Очищать при каждом запуске", color = TextPrim, fontSize = 14.sp)
                            Text("Новый файл при каждом запуске симуляции", color = TextSec, fontSize = 12.sp)
                        }
                        Switch(
                            checked = state.clearLogsOnStart,
                            onCheckedChange = { vm.setClearLogsOnStart(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Navy900, checkedTrackColor = Accent)
                        )
                    }
                    Text("Файл: <имя_проекта>_<дата-время>.skrilogs", color = TextSec, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                Text("Готово", color = Navy900)
            }
        }
    )
}

internal fun isValidPackageName(pkg: String): Boolean =
    pkg.matches(Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*){1,}\$"))
