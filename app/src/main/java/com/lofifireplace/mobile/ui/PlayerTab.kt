package com.lofifireplace.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lofifireplace.mobile.data.SearchThemeStore
import com.lofifireplace.mobile.data.TimeFormat
import com.lofifireplace.mobile.model.PlayerUiState
import com.lofifireplace.mobile.service.PlayerController
import com.lofifireplace.mobile.ui.theme.FireplaceColors

@Composable
fun PlayerTab(
    state: PlayerUiState,
    controller: PlayerController,
    onOpenLinkDialog: () -> Unit,
    onOpenThemesDialog: () -> Unit,
    onOpenSleepTimerDialog: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val s = state.settings
    val mode = s.playbackMode
    val isSearch = mode == "search_random"
    val isQueue = mode == "queue" || mode == "queue_random"
    val isRandom = mode.endsWith("_random")
    val activeTheme = remember(s.searchThemes, s.activeSearchThemeId) { SearchThemeStore.getActive(s) }

    var draggingSeek by remember { mutableStateOf(false) }
    var dragSeekPos by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Карточка «Сейчас играет» + прогресс-бар
        Surface(
            color = FireplaceColors.Card,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, FireplaceColors.Border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = state.trackTitle,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(iterations = Int.MAX_VALUE),
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.statusText,
                        color = FireplaceColors.Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = PlayerController.modeFriendlyName(mode),
                        color = FireplaceColors.Muted,
                        fontSize = 12.sp,
                    )
                }
                if (!state.activePlaylistLabel.isNullOrBlank() && mode.startsWith("playlist")) {
                    Text(
                        text = "Плейлист: ${state.activePlaylistLabel}",
                        color = FireplaceColors.Muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(8.dp))

                val seekable = !state.isLive && state.durationMs > 0L
                val displayedPos = if (draggingSeek) dragSeekPos.toLong() else state.positionMs
                Slider(
                    value = if (seekable) displayedPos.coerceIn(0L, state.durationMs).toFloat() else 0f,
                    onValueChange = {
                        draggingSeek = true
                        dragSeekPos = it
                    },
                    onValueChangeFinished = {
                        draggingSeek = false
                        controller.seekAbsolute(dragSeekPos.toLong())
                    },
                    valueRange = 0f..(if (seekable) state.durationMs.toFloat() else 1f),
                    enabled = seekable,
                    colors = SliderDefaults.colors(
                        thumbColor = FireplaceColors.Accent,
                        activeTrackColor = FireplaceColors.Accent,
                        inactiveTrackColor = FireplaceColors.Border,
                        disabledThumbColor = FireplaceColors.Muted,
                        disabledActiveTrackColor = FireplaceColors.Border,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = TimeFormat.formatMs(displayedPos),
                        color = Color.White,
                        fontSize = 12.sp,
                    )
                    Text(
                        text = when {
                            state.isLive -> "Эфир"
                            state.durationMs > 0L -> TimeFormat.formatMs(state.durationMs)
                            else -> "0:00"
                        },
                        color = FireplaceColors.Muted,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        // 2. Транспорт: Назад | -10с | Играть/Пауза | +10с | Дальше
        Surface(
            color = FireplaceColors.Card,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, FireplaceColors.Border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { controller.playPrevious() }) {
                    Icon(AppIcons.SkipPrevious, "Назад", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                IconButton(
                    onClick = { controller.seekRelative(-10) },
                    enabled = !state.isLive && state.durationMs > 0L,
                ) {
                    Icon(
                        AppIcons.Rewind10,
                        "-10с",
                        tint = if (!state.isLive && state.durationMs > 0L) Color.White else FireplaceColors.Border,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = FireplaceColors.Accent,
                    modifier = Modifier
                        .size(62.dp)
                        .clickable { controller.togglePlayPause() },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (state.isPlaying) AppIcons.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (state.isPlaying) "Пауза" else "Играть",
                                tint = Color.Black,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { controller.seekRelative(10) },
                    enabled = !state.isLive && state.durationMs > 0L,
                ) {
                    Icon(
                        AppIcons.Forward10,
                        "+10с",
                        tint = if (!state.isLive && state.durationMs > 0L) Color.White else FireplaceColors.Border,
                        modifier = Modifier.size(28.dp),
                    )
                }
                IconButton(onClick = { controller.playNext() }) {
                    Icon(AppIcons.SkipNext, "Дальше", tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
        }

        // 3. Быстрые действия: Избранное, По ссылке, Сначала, Браузер, Таймер сна
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            QuickChip(
                icon = if (state.isCurrentFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                label = if (state.isCurrentFavorite) "В избр." else "В избр.",
                active = state.isCurrentFavorite,
                modifier = Modifier.weight(1f),
                onClick = { onShowToast(controller.toggleCurrentFavorite()) },
            )
            QuickChip(
                icon = AppIcons.Link,
                label = "Ссылка",
                active = false,
                modifier = Modifier.weight(1f),
                onClick = onOpenLinkDialog,
            )
            QuickChip(
                icon = AppIcons.Replay,
                label = "Сначала",
                active = false,
                modifier = Modifier.weight(1f),
                onClick = { controller.restartCurrent() },
            )
            QuickChip(
                icon = AppIcons.Bedtime,
                label = state.sleepTimerRemainingMinutes?.let { "${it}м" } ?: "Сон",
                active = state.sleepTimerRemainingMinutes != null,
                modifier = Modifier.weight(1f),
                onClick = onOpenSleepTimerDialog,
            )
            QuickChip(
                icon = AppIcons.OpenExternal,
                label = "YouTube",
                active = false,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (state.trackUrl.isNotBlank()) onOpenInBrowser(state.trackUrl)
                    else onShowToast("Сначала включите трек")
                },
            )
        }

        // 4. Источник звука + Порядок (Случайно / По порядку) + Активная тема поиска
        Surface(
            color = FireplaceColors.Card,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, FireplaceColors.Border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "ИСТОЧНИК ЗВУКА",
                    color = FireplaceColors.Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ModeButton("Поиск", isSearch, Modifier.weight(1f)) {
                        controller.setPlaybackMode("search_random")
                    }
                    ModeButton("Плейлисты", mode.startsWith("playlist"), Modifier.weight(1f)) {
                        controller.setPlaybackMode("playlist_random")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ModeButton("Избранное", mode.startsWith("favorites"), Modifier.weight(1f)) {
                        controller.setPlaybackMode("favorites_random")
                    }
                    ModeButton("Очередь", isQueue, Modifier.weight(1f)) {
                        controller.setPlaybackMode(if (isQueue) mode else "queue")
                    }
                }

                // Порядок воспроизведения (для Плейлистов, Избранного и Очереди)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ModeButton(
                        label = "Случайно",
                        active = !isSearch && isRandom,
                        modifier = Modifier.weight(1f),
                        enabled = !isSearch,
                    ) {
                        when {
                            isQueue -> controller.setPlaybackMode("queue_random", autoStart = false)
                            mode.startsWith("favorites") -> controller.setPlaybackMode("favorites_random", autoStart = false)
                            mode.startsWith("playlist") -> controller.setPlaybackMode("playlist_random", autoStart = false)
                        }
                    }
                    ModeButton(
                        label = "По порядку",
                        active = !isSearch && !isRandom,
                        modifier = Modifier.weight(1f),
                        enabled = !isSearch,
                    ) {
                        when {
                            isQueue -> controller.setPlaybackMode("queue", autoStart = false)
                            mode.startsWith("favorites") -> controller.setPlaybackMode("favorites_sequential", autoStart = false)
                            mode.startsWith("playlist") -> controller.setPlaybackMode("playlist_sequential", autoStart = false)
                        }
                    }
                }

                // Активная тема поиска
                Surface(
                    color = FireplaceColors.Background,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, FireplaceColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenThemesDialog() },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Тема поиска",
                                color = FireplaceColors.Muted,
                                fontSize = 11.sp,
                            )
                            Text(
                                activeTheme.name,
                                color = if (isSearch) FireplaceColors.Accent else Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(AppIcons.Tune, contentDescription = "Темы", tint = FireplaceColors.Accent)
                    }
                }
            }
        }

        // 5. Громкость плеера и быстрые переключатели
        Surface(
            color = FireplaceColors.Card,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, FireplaceColors.Border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(AppIcons.VolumeUp, null, tint = FireplaceColors.Accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Громкость плеера: ${s.volume}%", color = Color.White, fontSize = 13.sp)
                }
                Slider(
                    value = s.volume.toFloat(),
                    onValueChange = { controller.setVolume(it.toInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = FireplaceColors.Accent,
                        activeTrackColor = FireplaceColors.Accent,
                        inactiveTrackColor = FireplaceColors.Border,
                    ),
                )
                SettingSwitchRow(
                    title = "Повторять текущий трек",
                    checked = s.loopVideo,
                    onCheckedChange = { controller.setLoopVideo(it) },
                )
                SettingSwitchRow(
                    title = "Экономия интернет-трафика",
                    checked = s.audioQuality == "low",
                    onCheckedChange = { controller.setLowTraffic(it) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ModeButton(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(9.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (active) FireplaceColors.Accent else FireplaceColors.Button,
            contentColor = if (active) Color.Black else Color.White,
            disabledContainerColor = FireplaceColors.Background,
            disabledContentColor = FireplaceColors.Muted,
        ),
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        color = if (active) Color(0xFF33281E) else FireplaceColors.Card,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (active) FireplaceColors.Accent else FireplaceColors.Border),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) FireplaceColors.Accent else Color.White,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                label,
                color = if (active) FireplaceColors.Accent else FireplaceColors.Muted,
                fontSize = 10.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp)
            if (subtitle != null) {
                Text(subtitle, color = FireplaceColors.Muted, fontSize = 11.sp)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = FireplaceColors.Accent,
                uncheckedThumbColor = FireplaceColors.Muted,
                uncheckedTrackColor = FireplaceColors.Background,
            ),
        )
    }
}
