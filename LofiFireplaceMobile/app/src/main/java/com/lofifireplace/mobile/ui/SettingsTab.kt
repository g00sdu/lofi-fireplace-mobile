package com.lofifireplace.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lofifireplace.mobile.data.AppLog
import com.lofifireplace.mobile.model.AppDefaults
import com.lofifireplace.mobile.model.PlayerUiState
import com.lofifireplace.mobile.service.PlayerController
import com.lofifireplace.mobile.ui.theme.FireplaceColors

@Composable
fun SettingsTab(
    state: PlayerUiState,
    controller: PlayerController,
    isBatteryUnrestricted: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onOpenThemesDialog: () -> Unit,
    onOpenSleepTimerDialog: () -> Unit,
    onRequestIgnoreBattery: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onCopyLog: (String) -> Unit,
    onShowToast: (String) -> Unit,
) {
    var showLogDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "Настройки",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )

        // 1. Единая резервная копия (совместима с ПК Lofi Fireplace 4.3.1!)
        SettingsCard("РЕЗЕРВНАЯ КОПИЯ (СОВМЕСТИМА С ПК 4.3.1)") {
            Text(
                "Экспортирует и импортирует в один JSON: избранные треки, URL-плейлисты, созданные плейлисты и пользовательские темы поиска.",
                color = FireplaceColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onExport,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FireplaceColors.Accent,
                        contentColor = Color.Black,
                    ),
                ) {
                    Text("Экспорт…", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onImport,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, FireplaceColors.Border),
                ) {
                    Text("Импорт…", color = Color.White)
                }
            }
        }

        // 2. Поиск, сон и фоновая работа
        SettingsCard("ПОИСК И ФОНОВАЯ РАБОТА") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenThemesDialog,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, FireplaceColors.Border),
                ) {
                    Text("Темы поиска…", color = Color.White, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = onOpenSleepTimerDialog,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, FireplaceColors.Border),
                ) {
                    Text(
                        state.sleepTimerRemainingMinutes?.let { "Сон: ${it}м" } ?: "Таймер сна…",
                        color = if (state.sleepTimerRemainingMinutes != null) FireplaceColors.Accent else Color.White,
                        fontSize = 13.sp,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (isBatteryUnrestricted) {
                    "Статус фоновой работы: Разрешена без ограничений ✓"
                } else {
                    "Статус фоновой работы: Система может ограничивать фон"
                },
                color = if (isBatteryUnrestricted) FireplaceColors.Ok else FireplaceColors.Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onRequestIgnoreBattery,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBatteryUnrestricted) FireplaceColors.Button else FireplaceColors.Accent,
                    contentColor = if (isBatteryUnrestricted) Color.White else Color.Black,
                ),
            ) {
                Text(
                    if (isBatteryUnrestricted) "Фон уже разрешён ✓" else "Разрешить работу в фоне (1 нажатие)",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onOpenAppSettings,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, FireplaceColors.Border),
            ) {
                Text("Открыть настройки приложения (Батарея)", color = Color.White, fontSize = 13.sp)
            }
            Text(
                "На Xiaomi / Samsung / Huawei можно дополнительно открыть карточку приложения выше → «Батарея» → «Без ограничений».",
                color = FireplaceColors.Muted,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        // 3. Логи и диагностика
        SettingsCard("ЛОГИ И ДИАГНОСТИКА") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { showLogDialog = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, FireplaceColors.Border),
                ) {
                    Text("Открыть лог", color = Color.White, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = {
                        onCopyLog(AppLog.dump())
                        onShowToast("Лог скопирован в буфер обмена")
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, FireplaceColors.Border),
                ) {
                    Text("Скопировать", color = Color.White, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    AppLog.clear()
                    onShowToast("Лог очищен")
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, FireplaceColors.Border),
            ) {
                Text("Очистить лог", color = FireplaceColors.Muted, fontSize = 13.sp)
            }
        }

        // 4. Сброс данных и о программе
        SettingsCard("ОБСЛУЖИВАНИЕ") {
            Button(
                onClick = { showResetConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FireplaceColors.Danger,
                    contentColor = Color.White,
                ),
            ) {
                Text("Сбросить все настройки и данные…", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Lofi Fireplace Mobile v${AppDefaults.VERSION} • Фоновый YouTube аудиоплеер (Media3 + NewPipeExtractor)",
                color = FireplaceColors.Muted,
                fontSize = 11.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    if (showLogDialog) {
        val logText = remember(showLogDialog) { AppLog.dump() }
        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            containerColor = FireplaceColors.Card,
            titleContentColor = FireplaceColors.Accent,
            title = { Text("Журнал работы", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        logText,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onCopyLog(logText)
                    onShowToast("Лог скопирован")
                    showLogDialog = false
                }) {
                    Text("Копировать", color = FireplaceColors.Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogDialog = false }) {
                    Text("Закрыть", color = FireplaceColors.Muted)
                }
            },
        )
    }

    if (showResetConfirm) {
        ConfirmDialog(
            title = "Сбросить все данные?",
            message = "Будут удалены избранное, плейлисты, очередь, темы поиска и настройки. Рекомендуем сначала сделать Экспорт.",
            confirmLabel = "Сбросить",
            onDismiss = { showResetConfirm = false },
            onConfirm = {
                controller.resetAllData()
                onShowToast("Все данные сброшены")
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        color = FireplaceColors.Card,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, FireplaceColors.Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                title,
                color = FireplaceColors.Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            content()
        }
    }
}
