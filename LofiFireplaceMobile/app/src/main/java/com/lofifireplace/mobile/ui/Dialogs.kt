package com.lofifireplace.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.lofifireplace.mobile.model.SearchTheme
import com.lofifireplace.mobile.ui.theme.FireplaceColors

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initialValue: String = "",
    confirmLabel: String = "Готово",
    singleLine: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FireplaceColors.Card,
        titleContentColor = FireplaceColors.Accent,
        textContentColor = Color.White,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = singleLine,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FireplaceColors.Accent,
                    unfocusedBorderColor = FireplaceColors.Border,
                    focusedLabelColor = FireplaceColors.Accent,
                    unfocusedLabelColor = FireplaceColors.Muted,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = FireplaceColors.Accent,
                ),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value.trim()) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = FireplaceColors.Accent,
                    contentColor = Color.Black,
                ),
            ) {
                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = FireplaceColors.Muted)
            }
        },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Удалить",
    danger: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FireplaceColors.Card,
        titleContentColor = if (danger) FireplaceColors.Danger else FireplaceColors.Accent,
        textContentColor = Color.White,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = { Text(message, color = FireplaceColors.Muted) },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (danger) FireplaceColors.Danger else FireplaceColors.Accent,
                    contentColor = if (danger) Color.White else Color.Black,
                ),
            ) {
                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = FireplaceColors.Muted)
            }
        },
    )
}

/** Диалог управления пресетами тем поиска (создание, выбор, редактирование, удаление + единый Экспорт/Импорт). */
@Composable
fun SearchThemesDialog(
    themes: List<SearchTheme>,
    activeThemeId: String,
    onSelect: (String) -> Unit,
    onAdd: (name: String, queries: String) -> Unit,
    onUpdate: (id: String, name: String, queries: String) -> Unit,
    onDelete: (String) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    var editingTheme by remember { mutableStateOf<SearchTheme?>(null) }
    var addingNew by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FireplaceColors.Card,
        titleContentColor = FireplaceColors.Accent,
        textContentColor = Color.White,
        title = { Text("Темы поиска", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Выберите пресет для режима «Поиск» или создайте свой:",
                    color = FireplaceColors.Muted,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(themes, key = { it.id }) { theme ->
                        val isActive = theme.id.equals(activeThemeId, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActive) Color(0xFF33281E) else FireplaceColors.Background,
                            border = BorderStroke(
                                1.dp,
                                if (isActive) FireplaceColors.Accent else FireplaceColors.Border,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(theme.id) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isActive) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = FireplaceColors.Accent,
                                                modifier = Modifier.padding(end = 4.dp),
                                            )
                                        }
                                        Text(
                                            theme.name,
                                            color = if (isActive) FireplaceColors.Accent else Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        theme.queries,
                                        color = FireplaceColors.Muted,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { editingTheme = theme }) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Редактировать",
                                        tint = FireplaceColors.Muted,
                                    )
                                }
                                if (themes.size > 1) {
                                    IconButton(onClick = { onDelete(theme.id) }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Удалить",
                                            tint = FireplaceColors.Danger,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { addingNew = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FireplaceColors.Accent,
                            contentColor = Color.Black,
                        ),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Новая тема", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onImport,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, FireplaceColors.Border),
                    ) {
                        Text("Импорт…", color = Color.White, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onExport,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, FireplaceColors.Border),
                    ) {
                        Text("Экспорт…", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = FireplaceColors.Accent, fontWeight = FontWeight.SemiBold)
            }
        },
    )

    if (addingNew) {
        ThemeEditorDialog(
            title = "Новая тема поиска",
            initialName = "",
            initialQueries = "",
            onDismiss = { addingNew = false },
            onSave = { name, queries ->
                onAdd(name, queries)
                addingNew = false
            },
        )
    }

    editingTheme?.let { theme ->
        ThemeEditorDialog(
            title = "Редактировать тему",
            initialName = theme.name,
            initialQueries = theme.queries,
            onDismiss = { editingTheme = null },
            onSave = { name, queries ->
                onUpdate(theme.id, name, queries)
                editingTheme = null
            },
        )
    }
}

@Composable
private fun ThemeEditorDialog(
    title: String,
    initialName: String,
    initialQueries: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var queries by remember(initialQueries) { mutableStateOf(initialQueries) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = FireplaceColors.Accent,
        unfocusedBorderColor = FireplaceColors.Border,
        focusedLabelColor = FireplaceColors.Accent,
        unfocusedLabelColor = FireplaceColors.Muted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = FireplaceColors.Accent,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FireplaceColors.Card,
        titleContentColor = FireplaceColors.Accent,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название темы") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors,
                )
                OutlinedTextField(
                    value = queries,
                    onValueChange = { queries = it },
                    label = { Text("Запросы через запятую") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, queries) },
                enabled = name.isNotBlank() && queries.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FireplaceColors.Accent,
                    contentColor = Color.Black,
                ),
            ) {
                Text("Сохранить", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = FireplaceColors.Muted)
            }
        },
    )
}

@Composable
fun SleepTimerDialog(
    currentMinutes: Int?,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(null to "Выключить таймер", 15 to "15 минут", 30 to "30 минут", 45 to "45 минут", 60 to "1 час", 90 to "1.5 часа")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FireplaceColors.Card,
        titleContentColor = FireplaceColors.Accent,
        title = { Text("Таймер сна", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { (mins, label) ->
                    val selected = (mins == null && currentMinutes == null) || (mins != null && currentMinutes == mins)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (selected) Color(0xFF33281E) else FireplaceColors.Background,
                                RoundedCornerShape(8.dp),
                            )
                            .clickable {
                                onSelect(mins)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(label, color = if (selected) FireplaceColors.Accent else Color.White)
                        if (selected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = FireplaceColors.Accent)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = FireplaceColors.Muted)
            }
        },
    )
}
