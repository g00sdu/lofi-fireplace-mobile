# Lofi Fireplace Mobile

![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Version](https://img.shields.io/badge/version-1.0.2-orange)

Фоновый YouTube-аудиоплеер для Android — мобильный компаньон настольного **Lofi Fireplace 4.3.1 (Windows)**. Играет музыку, плейлисты и прямые эфиры YouTube при выключенном экране, управляется с экрана блокировки и Bluetooth-гарнитуры и полностью совместим по формату резервных копий (JSON v2) с ПК-версией.

---

## Возможности

### Фоновое воспроизведение без фризов
- **AndroidX Media3 (`ExoPlayer` + `MediaSessionService`)**: полноценный `FOREGROUND_SERVICE_MEDIA_PLAYBACK` с `WakeLock` / `WifiLock`, шторкой уведомлений, экраном блокировки, кнопками гарнитуры, автопаузой при отключении наушников и обработкой звонков (Audio Focus).
- **Обход троттлинга YouTube CDN (`YoutubeChunkedDataSource`)**: прогрессивные аудиопотоки `googlevideo.com` загружаются чанками по 512 КБ (`&range=start-end`) с автоповтором при обрыве, а прямые эфиры (HLS) идут напрямую.
- **Приоритет аппаратного AAC/M4A**: при выключенной экономии трафика выбирается `m4a` (`>= 96 kbps`) для аппаратного DSP-декодирования и экономии батареи; увеличенный буфер (`DefaultLoadControl`: 60–120 сек).
- **Встроенный YouTube-движок (`NewPipeExtractor`)**: работает прямо на устройстве без сторонних серверов; поддерживает приём ссылок через системное меню **«Поделиться»** из YouTube и браузера.

### Режимы и управление библиотекой
- **7 режимов воспроизведения:**
  - **Поиск** (по настраиваемым пресетам *Тем поиска*);
  - **Плейлисты** (случайно / по порядку — YouTube-плейлисты и локальные плейлисты);
  - **Избранное** (случайно / по порядку — без повторов внутри раунда);
  - **Очередь → По порядку** и **Очередь → Случайно** (без перемешивания списка и без повтора одного трека подряд).
- **Управление треком:** прогресс-бар, перемотка `-10с / +10с`, кнопка **Сначала**, повтор текущего трека, **Таймер сна** (15–90 мин), режим **«Экономия трафика»**.
- **Вкладки «Очередь» и «Избранное»:** поиск, `+ Ссылка`, перестановка `↑ / ↓`, очистка, создание локального плейлиста из избранных треков, переименование.
- **Совместимый Экспорт / Импорт JSON v2:** переносит избранные треки, YouTube-плейлисты, локальные плейлисты и темы поиска между телефоном и Windows-версией **Lofi Fireplace 4.3.1**.
- **Встроенная диагностика (`Настройки → Журнал`):** файловый лог с тегами `[Кодек]`, `[Буфер]`, `[Чанк]`, `[Загрузка]`, `[Аудио]`, `[Фокус]` и перехватом критических исключений.

---

## Установка на телефон

1. Скачайте готовый **`LofiFireplace-Mobile-1.0.2.apk`** со страницы [Releases](../../releases).
2. Откройте файл на телефоне и установите (поверх `1.0.1` устанавливается обновлением без потери данных).
3. Разрешите уведомления для отображения мини-плеера в шторке и на экране блокировки.
4. Откройте в приложении **Настройки → Разрешить работу в фоне (1 нажатие)** (или *Открыть настройки приложения → Батарея → Без ограничений*), чтобы Android не усыплял звук при погашенном экране.

---

## Структура проекта

```text
LofiFireplaceMobile/
├── .github/workflows/build.yml   # GitHub Actions: тесты, сборка APK и публикация релизов
├── app/
│   ├── build.gradle.kts          # Конфигурация Android (minSdk 26, targetSdk 35, Compose, Media3)
│   └── src/
│       ├── main/java/com/lofifireplace/mobile/
│       │   ├── data/             # YouTubeRepository, LibraryData (JSON v2), AppLog, SettingsRepository
│       │   ├── model/            # Модели треков, плейлистов, режимов и резервной копии
│       │   ├── service/          # PlaybackService, PlayerController, YoutubeChunkedDataSource
│       │   └── ui/               # Экраны Jetpack Compose (Player, Queue, Favorites, Settings)
│       └── test/                 # JUnit 4 тесты основной логики
├── gradle/wrapper/               # Gradle Wrapper 8.10.2
└── gradle.properties             # Настройки JVM и Kotlin
```

---

## Сборка из исходников

Требуется **JDK 17** и **Android SDK (API 35)**.

```bash
# 1. Прогнать unit-тесты
./gradlew testDebugUnitTest

# 2. Собрать Release APK
./gradlew assembleRelease -x lintVitalRelease
```

Готовый APK появится по пути:
`app/build/outputs/apk/release/app-release.apk`

### Подпись релизным ключом (локально и в GitHub Actions)

По умолчанию `assembleRelease` подписывается debug-ключом, если не переданы переменные среды. Чтобы подписывать своим релизным `.jks`-ключом:

- **Локально** задайте переменные окружения:
  - `LOFI_KEYSTORE` — путь к файлу `.jks`
  - `LOFI_KEYSTORE_PASS` — пароль хранилища
  - `LOFI_KEY_ALIAS` — алиас ключа
  - `LOFI_KEY_PASS` — пароль ключа
- **В GitHub Actions** добавьте в *Settings → Secrets and variables → Actions*:
  - `LOFI_KEYSTORE_BASE64` — содержимое `.jks` в Base64 (`base64 -w 0 lofi-release.jks`)
  - `LOFI_KEYSTORE_PASS`, `LOFI_KEY_ALIAS`, `LOFI_KEY_PASS`

Для автоматического создания **GitHub Release** с прикреплённым APK достаточно запушить тег вида `v1.0.2`:

```bash
git tag v1.0.2
git push origin v1.0.2
```

---

## Лицензия

Проект распространяется под лицензией [MIT](LICENSE).
