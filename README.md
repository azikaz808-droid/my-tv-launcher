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
  | Seena | `com.seena.tv` (заглушка) |
  | Alpac | `com.alpac.tv` (заглушка) |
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
├── ui/HomeScreen.kt         # часы, дата, сетка, фон, фокус-анимация
└── ui/theme/Theme.kt        # тёмная палитра Material3
```

## Ограничения

- `minSdk 23`, `targetSdk 30` — под Android 11 приставки.
- **Package visibility (Android 11)**: пакеты плиток обязаны быть объявлены в `<queries>`
  манифеста, иначе `getLaunchIntentForPackage()` вернёт `null` и плитка будет серой.
  Добавляя новый тайл, не забудьте про `<queries>`.
- Подписи нет: debug-APK ставится вручную, для автообновления понадобится постоянный keystore.
- Плитки Seena/Alpac заранее заведены как заглушки; когда появятся реальные APK —
  достаточно поправить пакеты в `AppRepository.TARGETS`.
