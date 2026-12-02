package com.lofifireplace.mobile

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.lofifireplace.mobile.data.AppLog
import com.lofifireplace.mobile.ui.MainScreen
import com.lofifireplace.mobile.ui.theme.LofiFireplaceTheme

/**
 * Главная Activity: отображает Compose-интерфейс, принимает ссылки из системного «Поделиться»
 * и обрабатывает единый Экспорт / Импорт JSON через Storage Access Framework.
 */
class MainActivity : ComponentActivity() {
    private val app by lazy { application as LofiApp }
    private val isBatteryUnrestricted = mutableStateOf(false)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* no-op */ }

    private val exportBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@registerForActivityResult
            try {
                val json = app.playerController.exportBackupJson()
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(this, "Резервная копия сохранена", Toast.LENGTH_SHORT).show()
                AppLog.log("Экспорт резервной копии выполнен")
            } catch (ex: Exception) {
                Toast.makeText(this, "Ошибка экспорта: ${ex.message}", Toast.LENGTH_LONG).show()
            }
        }

    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            try {
                val text = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                } ?: throw IllegalStateException("Пустой файл")
                app.playerController.importBackupJson(text)
                    .onSuccess { summary ->
                        Toast.makeText(this, summary, Toast.LENGTH_LONG).show()
                    }
                    .onFailure { err ->
                        Toast.makeText(this, "Ошибка импорта: ${err.message}", Toast.LENGTH_LONG).show()
                    }
            } catch (ex: Exception) {
                Toast.makeText(this, "Ошибка чтения файла: ${ex.message}", Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshBatteryState()
        requestNotificationPermissionIfNeeded()
        handleShareIntent(intent)

        setContent {
            LofiFireplaceTheme {
                MainScreen(
                    controller = app.playerController,
                    isBatteryUnrestricted = isBatteryUnrestricted.value,
                    onExportBackup = {
                        exportBackupLauncher.launch("LofiFireplace-backup.json")
                    },
                    onImportBackup = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onOpenBrowser = { url ->
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        } catch (_: Exception) {
                            Toast.makeText(this, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRequestIgnoreBattery = ::requestIgnoreBatteryOptimizations,
                    onOpenAppSettings = ::openAppSystemSettings,
                    onCopyText = { text ->
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Lofi Fireplace Log", text))
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshBatteryState()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    private fun refreshBatteryState() {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isBatteryUnrestricted.value = pm?.isIgnoringBatteryOptimizations(packageName) == true
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimizations() {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm?.isIgnoringBatteryOptimizations(packageName) == true) {
            Toast.makeText(this, "Фоновая работа уже разрешена", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName"),
            )
            startActivity(intent)
        } catch (_: Exception) {
            openAppSystemSettings()
        }
    }

    private fun openAppSystemSettings() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null),
                )
            )
        } catch (_: Exception) {
            Toast.makeText(this, "Не удалось открыть настройки приложения", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        app.playerController.playFromLink(sharedText) { msg ->
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
