# MyTV Launcher — лаунчер для Tanix W2 (Android TV)

Минималистичный домашний экран в стиле Apple TV: крупные часы, дата и сетка плиток
с приложениями. Написан на Kotlin + Jetpack Compose, собирается в GitHub Actions
(Android Studio на компьютере не требуется).

## Экран

- **Часы** — 148 sp, тонкий шрифт, тикают каждую секунду.
- **Дата** — по-русски, например «Вторник, 2 декабря».
- **Сетка 7 плиток** (4 + 3, по центру):
  | Плитка | Пакет |
  |---|---|
  | SmartTube | `org.smarttube.stable` |
  | Televizo | `com.ottplay.ottplay` |
  | Seena | `com.seena.app` (APK v1.9.10 в `apks/`) |
  | Alpac | `cc.alcopa.tv` (APK пока нет) |
  | DDD Player | `top.rootu.dddplayer` |
  | File Manager+ | `com.alphainventor.filemanager` |
  | VAR.TV | `com.varmatch.sports` |

  Если приложения на устройстве нет — плитка остаётся на месте, но серая и неактивная
  (нажатие показывает «не установлен»).
- **Фокус** — плитка увеличивается до 1.10, вокруг появляется голубая рамка и свечение.
- **Обои** — тёмный градиент с сеткой, поверх — синяя подсветка.
- **Настройки** — кнопка «⚙ Настройки» в правом верхнем углу (открывает системные настройки).

## Подмена обоев без сборки APK

Положите картинку в приватную папку приложения и перезапустите лаунчер:

```bash
adb connect 192.168.1.121:41503
adb push wallpaper.png /sdcard/Android/data/ru.azik.mytvlauncher/files/wallpaper.png
adb shell am force-stop ru.azik.mytvlauncher
adb shell am start -n ru.azik.mytvlauncher/.MainActivity
```

Поддерживаются `wallpaper.png`, `wallpaper.jpg`, `wallpaper.webp`. Пока файла нет,
рисуется градиент из кода (`WallpaperLayer` в `ui/HomeScreen.kt`).

## Виртуальный курсор для VAR.TV (TouchBridge)

VAR.TV — тач-приложение, а пульт приставки присылает только D-pad. Лаунчер умеет включить
виртуальный курсор: служба доступности рисует круг поверх экрана, D-pad двигает его,
OK/Enter отправляет тап в точку курсора через `dispatchGesture`, Back не перехватывается.

При нажатии на плитку VAR.TV лаунчер спрашивает: «С курсором» / «Без курсора».
Первый раз службу нужно включить вручную:

1. В диалоге выберите «С курсором» — лаунчер сам откроет «Специальные возможности».
2. Найдите **MyTV TouchBridge** и включите.
3. Вернитесь и снова нажмите VAR.TV → «С курсором».

Или одной командой:

```bash
adb shell settings put secure enabled_accessibility_services ru.azik.mytvlauncher/ru.azik.mytvlauncher.touch.TouchBridgeService
adb shell settings put secure accessibility_enabled 1
```

Вернувшись на рабочий стол, лаунчер выключает курсор сам — иначе служба перехватывала бы
D-pad в самом лаунчере.

## Сборка

### В GitHub Actions (основной путь)

1. Запушьте этот репозиторий в `main` — workflow `Build Launcher APK` запустится сам.
2. Либо: **Actions → Build Launcher APK → Run workflow**.
3. Готовый файл: **Actions → последний запуск → Artifacts → my-tv-launcher-debug.zip**
   (внутри `app-debug.apk`).

### Локально (если появится JDK 17 и Android SDK)

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

### Подпись

Debug-сборка подписывается постоянным ключом `app/keystore.jks` (PKCS12, alias `mytv`,
пароль `mytv123`), поэтому новые APK ставятся поверх старых без «signatures do not match».
Ключ закоммичен осознанно: репозиторий личный, а обновления идут через CI.

Если понадобится сменить ключ: удалите старый APK с приставки
(`adb uninstall ru.azik.mytvlauncher`), обновите `signingConfigs` в `app/build.gradle.kts`
под новый keystore и соберите заново.

## Установка на приставку

```bash
adb connect 192.168.1.121:41503
adb install -r app-debug.apk
```

После установки нажмите **Home** — Android предложит выбрать лаунчер. Выберите
`MyTV Launcher` и «Всегда». Вернуть стоковый: **Настройки → Приложения → MyTV Launcher →
Домашний экран → снять выбор**, либо `adb shell pm clear-package ru.azik.mytvlauncher`.

## Структура

```
app/src/main/java/ru/azik/mytvlauncher/
├── MainActivity.kt          # вход, fullscreen, Compose-контент
├── data/AppRepository.kt    # список 7 приложений, иконки, installed-флаг
├── data/WallpaperProvider.kt# загрузка wallpaper.* из filesDir
├── touch/TouchBridgeService.kt  # служба доступности: курсор + dispatchGesture
├── touch/TouchBridgeSettings.kt # состояние курсора и проверка службы
├── ui/HomeScreen.kt         # часы, дата, сетка, фон, фокус-анимация, диалог VAR.TV
└── ui/theme/Theme.kt        # тёмная палитра Material3
app/src/main/res/xml/touch_bridge_service.xml  # конфиг службы доступности
app/keystore.jks             # постоянный ключ подписи (PKCS12, mytv/mytv123)
```

## Ограничения

- `minSdk 23`, `targetSdk 30` — под Android 11 приставки.
- **Package visibility (Android 11)**: пакеты плиток обязаны быть объявлены в `<queries>`
  манифеста, иначе `getLaunchIntentForPackage()` вернёт `null` и плитка будет серой.
  Добавляя новый тайл, не забудьте про `<queries>`.
- Подпись постоянная: `app/keystore.jks` (PKCS12, `mytv`/`mytv123`), см. «Подпись» выше.
- TouchBridge перехватывает D-pad только когда курсор включён; при выходе на рабочий стол
  лаунчер его выключает.
- Плитки Seena/Alpac заранее заведены как заглушки; когда появятся реальные APK —
  достаточно поправить пакеты в `AppRepository.TARGETS`.
