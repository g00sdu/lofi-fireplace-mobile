package com.lofifireplace.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import com.lofifireplace.mobile.model.FavoriteTrack
import com.lofifireplace.mobile.model.LocalPlaylist
import com.lofifireplace.mobile.model.PlayerUiState
import com.lofifireplace.mobile.service.PlayerController
import com.lofifireplace.mobile.ui.theme.FireplaceColors

@Composable
fun FavoritesTab(
    state: PlayerUiState,
    controller: PlayerController,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onShowToast: (String) -> Unit,
) {
    val s = state.settings
    val showPlaylists = s.favoriteViewPlaylists
    var query by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var renamingTrack by remember { mutableStateOf<FavoriteTrack?>(null) }
    var renamingPlaylist by remember { mutableStateOf<LocalPlaylist?>(null) }

    val totalPlaylists = s.localPlaylists.size + s.favoritePlaylists.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Вкладки: Треки / Плейлисты
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SubTabButton(
                label = "Треки (${s.favoriteTracks.size})",
                selected = !showPlaylists,
                modifier = Modifier.weight(1f),
                onClick = { controller.setFavoriteViewPlaylists(false) },
            )
            SubTabButton(
                label = "Плейлисты ($totalPlaylists)",
                selected = showPlaylists,
                modifier = Modifier.weight(1f),
                onClick = { controller.setFavoriteViewPlaylists(true) },
            )
        }

        // Кнопки действий: + Ссылка | Создать плейлист | Экспорт / Импорт
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.weight(1f).height(38.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FireplaceColors.Accent,
                    contentColor = Color.Black,
                ),
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ссылка", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
            Button(
                onClick = {
                    if (s.favoriteTracks.isEmpty()) onShowToast("В избранном нет треков для плейлиста")
                    else showCreatePlaylistDialog = true
                },
                modifier = Modifier.weight(1.3f).height(38.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FireplaceColors.Button,
                    contentColor = Color.White,
                ),
            ) {
                Icon(AppIcons.PlaylistAdd, null, tint = FireplaceColors.Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Создать плейлист", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedButton(
                onClick = onImport,
                modifier = Modifier.weight(1f).height(34.dp),
                contentPadding = PaddingValues(0.dp),
                border = BorderStroke(1.dp, FireplaceColors.Border),
            ) {
                Text("Импорт…", color = Color.White, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onExport,
                modifier = Modifier.weight(1f).height(34.dp),
                contentPadding = PaddingValues(0.dp),
                border = BorderStroke(1.dp, FireplaceColors.Border),
            ) {
                Text("Экспорт…", color = Color.White, fontSize = 12.sp)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Поиск…", color = FireplaceColors.Muted) },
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
            title = "Повторять избранное",
            checked = s.repeatFavorites,
            onCheckedChange = { controller.setRepeatFavorites(it) },
        )

        val q = query.trim()
        if (!showPlaylists) {
            val tracks = remember(s.favoriteTracks, q) {
                s.favoriteTracks.filter {
                    q.isEmpty() || it.title.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true)
                }
            }
            if (tracks.isEmpty()) {
                EmptyCenter(if (s.favoriteTracks.isEmpty()) "В избранном пока нет треков" else "Совпадений нет")
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(tracks, key = { it.url }) { track ->
                        Surface(
                            color = FireplaceColors.Card,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, FireplaceColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { controller.playFavoriteTrack(track) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    track.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        controller.copyTrackToQueue(track)
                                        onShowToast("Добавлено в очередь")
                                    },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(AppIcons.QueueMusic, "В очередь", tint = FireplaceColors.Muted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { renamingTrack = track },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Default.Edit, "Переименовать", tint = FireplaceColors.Muted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { controller.removeFavoriteTrack(track) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Default.Delete, "Удалить", tint = FireplaceColors.Danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val localFiltered = remember(s.localPlaylists, q) {
                s.localPlaylists.filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
            }
            val urlFiltered = remember(s.favoritePlaylists, q) {
                s.favoritePlaylists.filter { q.isEmpty() || it.contains(q, ignoreCase = true) }
            }
            if (localFiltered.isEmpty() && urlFiltered.isEmpty()) {
                EmptyCenter(
                    if (totalPlaylists == 0) "Нет плейлистов — создайте из избранного или добавьте ссылку"
                    else "Совпадений нет"
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(localFiltered, key = { "local-${it.id}" }) { pl ->
                        Surface(
                            color = FireplaceColors.Card,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, FireplaceColors.Accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { controller.playLocalPlaylist(pl) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "♫ ${pl.name}",
                                        color = FireplaceColors.Accent,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "Локальный плейлист • треков: ${pl.tracks.size}",
                                        color = FireplaceColors.Muted,
                                        fontSize = 11.sp,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        controller.appendLocalPlaylistToQueue(pl)
                                        onShowToast("Добавлено в очередь: ${pl.tracks.size}")
                                    },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(AppIcons.QueueMusic, "В очередь", tint = FireplaceColors.Muted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { renamingPlaylist = pl },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Default.Edit, "Переименовать", tint = FireplaceColors.Muted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { controller.deleteLocalPlaylist(pl) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Default.Delete, "Удалить", tint = FireplaceColors.Danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    items(urlFiltered, key = { "url-$it" }) { url ->
                        Surface(
                            color = FireplaceColors.Card,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, FireplaceColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { controller.playUrlPlaylist(url) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    url,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { controller.removeFavoritePlaylistUrl(url) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Default.Delete, "Удалить", tint = FireplaceColors.Danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        TextInputDialog(
            title = "Добавить в избранное",
            label = "Ссылка на видео или плейлист YouTube",
            confirmLabel = "Добавить",
            onDismiss = { showAddDialog = false },
            onConfirm = { url ->
                showAddDialog = false
                controller.addLinkToLibrary(url, toFavorites = true, onMessage = onShowToast)
            },
        )
    }

    if (showCreatePlaylistDialog) {
        TextInputDialog(
            title = "Создать плейлист",
            label = "Название (из ${s.favoriteTracks.size} избранных треков)",
            initialValue = "Мой плейлист",
            confirmLabel = "Создать",
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name ->
                showCreatePlaylistDialog = false
                controller.createLocalPlaylistFromFavorites(name)
                    .onSuccess { pl -> onShowToast("Создан плейлист «${pl.name}» (${pl.tracks.size})") }
                    .onFailure { err -> onShowToast(err.message ?: "Ошибка создания") }
            },
        )
    }

    renamingTrack?.let { t ->
        TextInputDialog(
            title = "Переименовать трек",
            label = "Новое название",
            initialValue = t.title,
            confirmLabel = "Сохранить",
            onDismiss = { renamingTrack = null },
            onConfirm = { newTitle ->
                controller.renameFavoriteTrack(t, newTitle)
                renamingTrack = null
            },
        )
    }

    renamingPlaylist?.let { pl ->
        TextInputDialog(
            title = "Переименовать плейлист",
            label = "Новое название",
            initialValue = pl.name,
            confirmLabel = "Сохранить",
            onDismiss = { renamingPlaylist = null },
            onConfirm = { newName ->
                controller.renameLocalPlaylist(pl, newName)
                renamingPlaylist = null
            },
        )
    }
}

@Composable
private fun SubTabButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(9.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) FireplaceColors.Accent else FireplaceColors.Button,
            contentColor = if (selected) Color.Black else Color.White,
        ),
    ) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.EmptyCenter(text: String) {
    Box(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = FireplaceColors.Muted, fontSize = 14.sp)
    }
}
