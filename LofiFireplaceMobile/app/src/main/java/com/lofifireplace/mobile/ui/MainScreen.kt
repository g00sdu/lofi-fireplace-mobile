package com.lofifireplace.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lofifireplace.mobile.model.AppDefaults
import com.lofifireplace.mobile.service.PlayerController
import com.lofifireplace.mobile.ui.theme.FireplaceColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    controller: PlayerController,
    isBatteryUnrestricted: Boolean,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenBrowser: (String) -> Unit,
    onRequestIgnoreBattery: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onCopyText: (String) -> Unit,
) {
    val state by controller.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showThemesDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    fun showToast(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = FireplaceColors.Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = FireplaceColors.Card,
                    titleContentColor = FireplaceColors.Accent,
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            AppIcons.Flame,
                            contentDescription = null,
                            tint = FireplaceColors.Accent,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Lofi Fireplace",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "v${AppDefaults.VERSION}",
                            color = FireplaceColors.Muted,
                            fontSize = 12.sp,
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = FireplaceColors.Card) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Color.Black,
                    selectedTextColor = FireplaceColors.Accent,
                    indicatorColor = FireplaceColors.Accent,
                    unselectedIconColor = FireplaceColors.Muted,
                    unselectedTextColor = FireplaceColors.Muted,
                )
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = "Плеер") },
                    label = { Text("Плеер", fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(AppIcons.QueueMusic, contentDescription = "Очередь") },
                    label = { Text("Очередь", fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Favorite, contentDescription = "Избранное") },
                    label = { Text("Избранное", fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Настройки") },
                    label = { Text("Настройки", fontSize = 11.sp) },
                    colors = navColors,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                0 -> PlayerTab(
                    state = state,
                    controller = controller,
                    onOpenLinkDialog = { showLinkDialog = true },
                    onOpenThemesDialog = { showThemesDialog = true },
                    onOpenSleepTimerDialog = { showSleepDialog = true },
                    onOpenInBrowser = onOpenBrowser,
                    onShowToast = ::showToast,
                )
                1 -> QueueTab(
                    state = state,
                    controller = controller,
                    onShowToast = ::showToast,
                )
                2 -> FavoritesTab(
                    state = state,
                    controller = controller,
                    onExport = onExportBackup,
                    onImport = onImportBackup,
                    onShowToast = ::showToast,
                )
                3 -> SettingsTab(
                    state = state,
                    controller = controller,
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    onExport = onExportBackup,
                    onImport = onImportBackup,
                    onOpenThemesDialog = { showThemesDialog = true },
                    onOpenSleepTimerDialog = { showSleepDialog = true },
                    onRequestIgnoreBattery = onRequestIgnoreBattery,
                    onOpenAppSettings = onOpenAppSettings,
                    onCopyLog = onCopyText,
                    onShowToast = ::showToast,
                )
            }
        }
    }

    if (showLinkDialog) {
        TextInputDialog(
            title = "Включить по ссылке",
            label = "Видео или плейлист YouTube",
            confirmLabel = "Играть",
            onDismiss = { showLinkDialog = false },
            onConfirm = { raw ->
                showLinkDialog = false
                controller.playFromLink(raw, onMessage = ::showToast)
            },
        )
    }

    if (showThemesDialog) {
        SearchThemesDialog(
            themes = state.settings.searchThemes,
            activeThemeId = state.settings.activeSearchThemeId,
            onSelect = { id ->
                controller.selectSearchTheme(id)
                showToast("Тема поиска выбрана")
            },
            onAdd = { name, queries ->
                controller.addSearchTheme(name, queries)
                    .onSuccess { showToast("Тема «$name» добавлена") }
                    .onFailure { showToast(it.message ?: "Ошибка") }
            },
            onUpdate = { id, name, queries ->
                controller.updateSearchTheme(id, name, queries)
                    .onSuccess { showToast("Тема сохранена") }
                    .onFailure { showToast(it.message ?: "Ошибка") }
            },
            onDelete = { id ->
                controller.deleteSearchTheme(id)
                showToast("Тема удалена")
            },
            onExport = onExportBackup,
            onImport = onImportBackup,
            onDismiss = { showThemesDialog = false },
        )
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            currentMinutes = state.sleepTimerRemainingMinutes,
            onSelect = { mins ->
                controller.setSleepTimer(mins)
                showToast(mins?.let { "Таймер сна: $it мин" } ?: "Таймер сна отключён")
            },
            onDismiss = { showSleepDialog = false },
        )
    }
}
