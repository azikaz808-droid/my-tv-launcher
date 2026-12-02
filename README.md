# MyTV Launcher — лаунчер для Tanix W2 (Android TV)

Минималистичный домашний экран в стиле Apple TV: крупные часы, дата, сетка плиток
с приложениями, погода и голосовой поиск. Написан на Kotlin + Jetpack Compose,
собирается в GitHub Actions (Android Studio на компьютере не требуется).

Версия 1.2.

## Экран

- **Часы** — 148 sp, тонкий шрифт, тикают каждую секунду.
- **Дата** — по-русски, например «Вторник, 2 декабря».
- **Сетка 7 плиток** (4 + 3, по центру):
  | Плитка | Что открывает |
  |---|---|
  | SmartTube | `org.smarttube.stable` |
  | Televizo | `com.ottplay.ottplay` |
  | Seena | `com.seena.app` |
  | Alpac | `cc.alcopa.tv` |
  | File Manager+ | `com.alphainventor.filemanager` |
  | VAR.TV | `com.varmatch.sports` |
  | Все приложения | системный список приложений Android |

  Если приложения на устройстве нет — плитка остаётся на месте, но серая и неактивная
  (нажатие показывает «не установлен»).
- **Фокус** — плитка увеличивается до 1.10, вокруг появляется голубая рамка и свечение.
- **Погода** — правый верхний угол, Смоленск, [Open-Meteo](https://open-meteo.com)
  (бесплатно, без ключа). Нажатие на плитку — обновить. Кэш живёт 10 минут и переживает
  отсутствие сети.
- **Индикатор сети** — рядом с погодой: Wi-Fi или LAN (Ethernet), зелёный — интернет есть.
- **Голос** — кнопка «Голос» запускает системный голосовой поиск Android TV
  (`ACTION_ASSIST`, его обслуживает Google TV, при отсутствии — `ACTION_VOICE_COMMAND`).
- **Настройки** — кнопка «⚙ Настройки» рядом, открывает системные настройки.

## Обои

Картинки берутся из папки приложения (создаётся автоматически):

```
/sdcard/Android/data/ru.azik.mytvlauncher/files/wallpapers/
```

- Поддерживаются `png`, `jpg`, `jpeg`, `webp`, `bmp`.
- При каждом старте и каждом возврате на рабочий стол выбирается **случайная** картинка,
  предыдущая не повторяется.
- Поверх фото всегда рисуется тёмный градиент (scrim), поэтому иконки и часы читаются
  на любом изображении.
- Если папка пуста — используется градиент с сеткой из кода.

Залить картинки с компьютера:

```bash
adb connect 192.168.1.121:41503
adb push "D:\Pictures\tv\*.jpg" /sdcard/Android/data/ru.azik.mytvlauncher/files/wallpapers/
adb shell am force-stop ru.azik.mytvlauncher
```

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

## Установка на приставку

```bash
adb connect 192.168.1.121:41503
adb install -r app-debug.apk
```

После установки нажмите **Home** — Android предложит выбрать лаунчер. Выберите
`MyTV Launcher` и «Всегда». Вернуть стоковый: **Настройки → Приложения → MyTV Launcher →
Домашний экран → снять выбор**.

## Структура

```
app/src/main/java/ru/azik/mytvlauncher/
├── MainActivity.kt              # вход, fullscreen, Compose-контент
├── data/AppRepository.kt        # список 6 приложений, иконки, installed-флаг, кэш иконок
├── data/WallpaperProvider.kt    # случайные обои из files/wallpapers/
├── data/WeatherProvider.kt      # Open-Meteo + кэш в SharedPreferences
├── data/NetworkStatus.kt        # Wi-Fi / LAN / мобильная сеть
├── data/SystemActions.kt        # «Все приложения» и голосовой поиск
├── touch/TouchBridgeService.kt  # служба доступности: курсор + dispatchGesture
├── touch/TouchBridgeSettings.kt # состояние курсора и проверка службы
├── ui/HomeScreen.kt             # часы, погода, сетка, фон, фокус, диалог VAR.TV
└── ui/theme/Theme.kt            # тёмная палитра Material3
app/src/main/res/xml/touch_bridge_service.xml  # конфиг службы доступности
app/keystore.jks                 # постоянный ключ подписи (PKCS12, mytv/mytv123)
```

## Ограничения

- `minSdk 23`, `targetSdk 30` — под Android 11 приставки.
- **Package visibility (Android 11)**: пакеты плиток обязаны быть объявлены в `<queries>`
  манифеста, иначе `getLaunchIntentForPackage()` вернёт `null` и плитка будет серой.
  Добавляя новый плитку, не забудьте про `<queries>`.
- На приставке нет обработчика `ACTION_ALL_APPS`, поэтому «Все приложения» открывает
  системный экран «Приложения» через `Settings.ACTION_APPLICATION_SETTINGS`.
- TouchBridge перехватывает D-pad только когда курсор включён; при выходе на рабочий стол
  лаунчер его выключает.
- Погода и голосовой поиск требуют интернета; при сбитых часах приставки HTTPS может
  не проходить — погода останется из кэша.
