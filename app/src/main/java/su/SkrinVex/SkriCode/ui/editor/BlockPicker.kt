package su.SkrinVex.SkriCode.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import su.SkrinVex.SkriCode.block.*
import su.SkrinVex.SkriCode.data.ScriptEvent
import su.SkrinVex.SkriCode.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BlockPickerSheet(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var selectedCategory by remember { mutableStateOf<BlockCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val allBlocks = BlockRegistry.byCategory()
    val categories = allBlocks.keys.toList()
    
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Surface1,
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Surface3))
            }
        }
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text("Добавить блок", color = TextPrim, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Поиск блоков...", color = TextSec) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = TextSec) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Surface3,
                    focusedTextColor = TextPrim,
                    unfocusedTextColor = TextPrim,
                    cursorColor = Accent
                )
            )
            
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("Все") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Accent,
                            selectedLabelColor = Navy900,
                            containerColor = Surface2,
                            labelColor = TextSec
                        )
                    )
                }
                items(categories.size) { i ->
                    val cat = categories[i]
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                        leadingIcon = { Icon(categoryIcon(cat), null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = categoryColor(cat).copy(alpha = 0.2f),
                            selectedLabelColor = categoryColor(cat),
                            containerColor = Surface2,
                            labelColor = TextSec
                        )
                    )
                }
            }
            
            LazyColumn(contentPadding = PaddingValues(bottom = 32.dp), modifier = Modifier.fillMaxWidth()) {
                val filtered = if (selectedCategory == null) allBlocks else allBlocks.filterKeys { it == selectedCategory }
                val searched = if (searchQuery.isBlank()) {
                    filtered
                } else {
                    filtered.mapValues { (_, metas) ->
                        metas.filter { meta ->
                            meta.displayName.contains(searchQuery, ignoreCase = true) ||
                            meta.description.contains(searchQuery, ignoreCase = true)
                        }
                    }.filterValues { it.isNotEmpty() }
                }
                
                searched.forEach { (category, metas) ->
                    if (selectedCategory == null && searchQuery.isBlank()) {
                        item {
                            Text(category.label.uppercase(), color = categoryColor(category),
                                fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp))
                        }
                    }
                    items(metas.size) { i ->
                        val meta = metas[i]
                        val color = categoryColor(meta.category)
                        Card(onClick = { onPick(meta.type) },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Surface2)) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center) {
                                    Icon(categoryIcon(meta.category), null, tint = color, modifier = Modifier.size(22.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(meta.displayName, color = TextPrim, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                    Text(meta.description, color = TextSec, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun categoryColor(cat: BlockCategory) = when (cat) {
    BlockCategory.OUTPUT     -> Accent
    BlockCategory.CONTROL    -> Warning
    BlockCategory.MATH       -> Color(0xFF60A5FA)
    BlockCategory.LOGIC      -> Color(0xFFA78BFA)
    BlockCategory.STRING     -> Color(0xFF34D399)
    BlockCategory.VARIABLE   -> Color(0xFFFB923C)
    BlockCategory.SIMULATION -> Color(0xFFF472B6)
    BlockCategory.SPRITE     -> Color(0xFFFFD700)
    BlockCategory.PHYSICS    -> Color(0xFF22D3EE)
    BlockCategory.CAMERA     -> Color(0xFF4ADE80)
    BlockCategory.AUDIO      -> Color(0xFFE879F9)
    BlockCategory.WIDGET     -> Color(0xFF818CF8)
    BlockCategory.FUNCTION   -> Color(0xFFA855F7)
    BlockCategory.COMMENT    -> Color(0xFF9CA3AF)
}

fun categoryIcon(cat: BlockCategory): ImageVector = when (cat) {
    BlockCategory.OUTPUT     -> Icons.Default.Output
    BlockCategory.CONTROL    -> Icons.Default.Tune
    BlockCategory.MATH       -> Icons.Default.Calculate
    BlockCategory.LOGIC      -> Icons.Default.AccountTree
    BlockCategory.STRING     -> Icons.Default.TextFields
    BlockCategory.VARIABLE   -> Icons.Default.DataObject
    BlockCategory.SIMULATION -> Icons.Default.Widgets
    BlockCategory.SPRITE     -> Icons.Default.Image
    BlockCategory.PHYSICS    -> Icons.Default.Science
    BlockCategory.CAMERA     -> Icons.Default.Videocam
    BlockCategory.AUDIO      -> Icons.Default.MusicNote
    BlockCategory.WIDGET     -> Icons.Default.SmartButton
    BlockCategory.FUNCTION   -> Icons.Default.Functions
    BlockCategory.COMMENT    -> Icons.AutoMirrored.Filled.Comment
}

fun eventIcon(event: ScriptEvent): ImageVector = when (event) {
    ScriptEvent.ON_START         -> Icons.Default.PlayArrow
    ScriptEvent.ON_TAP           -> Icons.Default.TouchApp
    ScriptEvent.ON_HOLD          -> Icons.Default.PanTool
    ScriptEvent.ON_COLLISION     -> Icons.Default.Bolt
    ScriptEvent.ON_COLLISION_END -> Icons.Default.CallMissed
    ScriptEvent.FUNCTION         -> Icons.Default.Functions
}
