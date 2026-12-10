package su.SkrinVex.SkriCode.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import su.SkrinVex.SkriCode.block.*
import su.SkrinVex.SkriCode.ui.theme.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SceneTabsRow(
    scenes: List<su.SkrinVex.SkriCode.data.Scene>,
    activeId: String,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onSendToBackpack: (su.SkrinVex.SkriCode.data.Scene) -> Unit = {}
) {
    var renamingId by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    Row(
        Modifier.fillMaxWidth().background(Color(0xFF0D1120))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Default.Layers, null, tint = TextSec, modifier = Modifier.size(14.dp))
        scenes.forEachIndexed { idx, scene ->
            val isActive = scene.id == activeId
            val isStart = idx == 0
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isActive) Color(0xFF1E2A4A) else Color.Transparent)
                    .border(if (isActive) 1.dp else 0.dp, if (isActive) Accent.copy(0.5f) else Color.Transparent, RoundedCornerShape(6.dp))
                    .combinedClickable(
                        onClick = { onSelect(scene.id) },
                        onLongClick = { renamingId = scene.id; renameText = scene.name }
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isStart) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "Стартовая сцена",
                            tint = if (isActive) Accent else Color(0xFF4ADE80),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        scene.name,
                        color = if (isActive) Accent else TextSec,
                        fontSize = 12.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
        IconButton(onClick = onAdd, modifier = Modifier.size(24.dp)) {
            Icon(Icons.Default.Add, "Добавить сцену", tint = TextSec, modifier = Modifier.size(16.dp))
        }
    }

    // Диалог настройки/перемещения/переименования/удаления сцены
    renamingId?.let { id ->
        val sceneIndex = scenes.indexOfFirst { it.id == id }
        val scene = scenes.getOrNull(sceneIndex) ?: return@let
        val canMoveLeft = sceneIndex > 0
        val canMoveRight = sceneIndex != -1 && sceneIndex < scenes.size - 1
        val isStartScene = sceneIndex == 0

        AlertDialog(
            onDismissRequest = { renamingId = null },
            containerColor = Surface2,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Layers, null, tint = Accent, modifier = Modifier.size(18.dp))
                    Text("Сцена «${scene.name}»", color = TextPrim, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = renameText, onValueChange = { renameText = it },
                        label = { Text("Название") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Accent, unfocusedBorderColor = Color(0xFF2A2F3E),
                            focusedLabelColor = Accent, focusedTextColor = TextPrim, unfocusedTextColor = TextPrim, cursorColor = Accent
                        )
                    )

                    if (isStartScene) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF4ADE80).copy(0.12f))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(14.dp))
                            Text("Стартовая сцена (запускается первой)", color = Color(0xFF4ADE80), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    OutlinedButton(
                        onClick = { onSendToBackpack(scene); renamingId = null },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF472B6))
                    ) {
                        Icon(Icons.Default.Backpack, null, tint = Color(0xFFF472B6), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Отправить сцену в рюкзак", fontSize = 12.sp, color = Color(0xFFF472B6))
                    }

                    if (scenes.size > 1) {
                        Text("Порядок сцен:", color = TextSec, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (canMoveLeft) {
                                OutlinedButton(
                                    onClick = {
                                        onMove(sceneIndex, sceneIndex - 1)
                                        renamingId = null
                                    },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrim)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Влево", fontSize = 12.sp)
                                }
                            }
                            if (canMoveRight) {
                                OutlinedButton(
                                    onClick = {
                                        onMove(sceneIndex, sceneIndex + 1)
                                        renamingId = null
                                    },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrim)
                                ) {
                                    Text("Вправо", fontSize = 12.sp)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        if (!isStartScene) {
                            OutlinedButton(
                                onClick = {
                                    onMove(sceneIndex, 0)
                                    renamingId = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF4ADE80))
                            ) {
                                Icon(Icons.Default.PlayArrow, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Сделать стартовой (первой)", fontSize = 12.sp, color = Color(0xFF4ADE80))
                            }
                        }

                        Spacer(Modifier.height(2.dp))
                        TextButton(
                            onClick = { onDelete(id); renamingId = null },
                            colors = ButtonDefaults.textButtonColors(contentColor = Danger),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Icon(Icons.Default.DeleteOutline, null, tint = Danger, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Удалить сцену", fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onRename(id, renameText.trim().ifBlank { scene.name }); renamingId = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) { Text("Сохранить", color = Color.Black) }
            },
            dismissButton = { TextButton(onClick = { renamingId = null }) { Text("Отмена", color = TextSec) } }
        )
    }
}
