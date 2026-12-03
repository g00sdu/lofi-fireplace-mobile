package com.lofifireplace.mobile

import android.app.Application
import android.os.Build
import com.lofifireplace.mobile.data.AppLog
import com.lofifireplace.mobile.data.OkHttpDownloader
import com.lofifireplace.mobile.data.SettingsRepository
import com.lofifireplace.mobile.data.YouTubeRepository
import com.lofifireplace.mobile.service.PlayerController
import com.lofifireplace.mobile.model.AppDefaults
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

/** Точка инициализации приложения: постоянный лог, перехватчик сбоев, NewPipeExtractor и контроллер. */
class LofiApp : Application() {
    lateinit var downloader: OkHttpDownloader
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var youtubeRepository: YouTubeRepository
        private set
    lateinit var playerController: PlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)

        // Сохраняем стек любого необработанного исключения на диск до завершения процесса
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            AppLog.logError("FATAL(${thread.name})", throwable)
            prevHandler?.uncaughtException(thread, throwable)
        }

        AppLog.log("Lofi Fireplace Mobile v${AppDefaults.VERSION} запущен (Android API ${Build.VERSION.SDK_INT})")
        downloader = OkHttpDownloader()
        NewPipe.init(downloader, Localization.DEFAULT, ContentCountry.DEFAULT)
        settingsRepository = SettingsRepository(this)
        youtubeRepository = YouTubeRepository()
        playerController = PlayerController(this, settingsRepository, youtubeRepository)
    }
}
