package com.lofifireplace.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lofifireplace.mobile.model.PlayerUiState
import com.lofifireplace.mobile.service.PlayerController
import com.lofifireplace.mobile.ui.theme.FireplaceColors

@Composable
fun QueueTab(
    state: PlayerUiState,
    controller: PlayerController,
    onShowToast: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val queue = state.settings.queue
    val filtered = remember(queue, query) {
        val q = query.trim()
        queue.mapIndexed { idx, track -> idx to track }
            .filter { (_, t) ->
                q.isEmpty() ||
                    t.title.contains(q, ignoreCase = true) ||
                    t.url.contains(q, ignoreCase = true)
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Очередь (${queue.size})",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FireplaceColors.Accent,
                        contentColor = Color.Black,
                    ),
                    shape = RoundedCornerShape(9.dp),
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ссылка", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = {
                        if (queue.isEmpty()) onShowToast("Очередь уже пуста")
                        else showClearConfirm = true
                    },
                    border = BorderStroke(1.dp, FireplaceColors.Danger),
                    shape = RoundedCornerShape(9.dp),
                ) {
                    Icon(AppIcons.ClearSweep, null, tint = FireplaceColors.Danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Очистить", color = FireplaceColors.Danger, fontSize = 13.sp)
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Поиск по очереди…", color = FireplaceColors.Muted) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FireplaceColors.Accent,
                unfocusedBorderColor = FireplaceColors.Border,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = FireplaceColors.Accent,
            ),
        )

        SettingSwitchRow(
            title = "Повторять очередь",
            checked = state.settings.repeatQueue,
            onCheckedChange = { controller.setRepeatQueue(it) },
        )

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (queue.isEmpty()) "Очередь пуста — добавьте видео или плейлист YouTube"
                    else "Совпадений нет",
                    color = FireplaceColors.Muted,
                    fontSize = 14.sp,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(filtered, key = { pos, (origIdx, t) -> "$origIdx-${t.url}-$pos" }) { _, (origIdx, track) ->
                    val isCurrent = origIdx == state.currentQueueIndex
                    Surface(
                        color = if (isCurrent) Color(0xFF33281E) else FireplaceColors.Card,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isCurrent) FireplaceColors.Accent else FireplaceColors.Border,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { controller.playQueueAt(origIdx) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isCurrent) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = "Играет",
                                    tint = FireplaceColors.Accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Text(
                                    "${origIdx + 1}",
                                    color = FireplaceColors.Accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.width(24.dp),
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    track.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { controller.moveQueueItem(origIdx, -1) },
                                enabled = origIdx > 0,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    Icons.Default.KeyboardArrowUp,
                                    "Выше",
                                    tint = if (origIdx > 0) FireplaceColors.Muted else FireplaceColors.Border,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = { controller.moveQueueItem(origIdx, 1) },
                                enabled = origIdx < queue.lastIndex,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    "Ниже",
                                    tint = if (origIdx < queue.lastIndex) FireplaceColors.Muted else FireplaceColors.Border,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    val added = controller.copyTrackToFavorites(track)
                                    onShowToast(if (added) "Добавлено в избранное" else "Уже в избранном")
                                },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(Icons.Default.FavoriteBorder, "В избранное", tint = FireplaceColors.Muted, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { controller.removeQueueAt(origIdx) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(Icons.Default.Delete, "Удалить", tint = FireplaceColors.Danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
    }

    if (showAddDialog) {
        TextInputDialog(
            title = "Добавить в очередь",
            label = "Ссылка на видео или плейлист YouTube",
            confirmLabel = "Добавить",
            onDismiss = { showAddDialog = false },
            onConfirm = { url ->
                showAddDialog = false
                controller.addLinkToLibrary(url, toFavorites = false, onMessage = onShowToast)
            },
        )
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = "Очистить очередь?",
            message = "Удалить все треки (${queue.size}) из списка очереди?",
            confirmLabel = "Очистить",
            onDismiss = { showClearConfirm = false },
            onConfirm = {
                controller.clearQueue()
                onShowToast("Очередь очищена")
            },
        )
    }
}
