# MyTV Launcher

Кастомный лаунчер для Android TV (Tanix W2, Android 11): стиль «Liquid Glass» в духе Apple TV,
виджеты, голосовой поиск, пульт с телефона через браузер и запуск трансляции (Cast).

## Что умеет (версия 2.1)

- **Главный экран**: горизонтальная карусель широких плиток-иконок (`LazyRow`) у нижнего края,
  плавный фокус для D-pad, стеклянные поверхности с рамкой и подсветкой.
- **Верхняя панель**: три одинаковых квадратных стеклянных кнопки — микрофон (голосовой поиск),
  сеть (Wi-Fi / Ethernet-кабель, клик открывает настройки) и шестерёнка.
- **Все приложения**: сетка (`LazyVerticalGrid`) в том же стиле, с кнопкой «Назад».
- **Виджеты** (можно скрыть в настройках ⚙, оба виджета одного размера по центру):
  - часы ~90sp и дата;
  - погода на 7 дней, Open-Meteo, Смоленск: температура, влажность, ветер (м/с),
    давление (мм рт. ст.), вероятность осадков по дням;
  - крипта CoinGecko: BTC, ETH, VET, ETHFI, ENA (USD) и кросскурс VTHO/VET, цифры выровнены
    по правому краю;
  - индикатор сети: Wi-Fi/LAN (при Ethernet иконка кабеля), клик открывает настройки Wi-Fi.
- **Плитки**: долгое нажатие (OK с задержкой) — меню «Скрыть / Влево / Вправо»; в настройках
  есть полноценный редактор с галочками и стрелками. Порядок и видимость хранятся в
  SharedPreferences (`launcher_tiles`).
- **Голосовой поиск**: `SpeechRecognizer` + полупрозрачный оверлей; при нескольких поисковиках
  показывается меню «SmartTube / Seena / Alpac», иначе запрос сразу уходит в доступный.
- **Пульт с телефона**: встроенный HTTP-сервер на порту 8080, адрес показывается в настройках;
  HTML-страница с кнопками D-pad, OK, Back, Home и громкостью.
- **Трансляция**: плитка «Трансляция» запускает системный Miracast (`com.droidlogic.miracast`).

## Сборка

Только GitHub Actions (Android Studio не нужна): workflow `.github/workflows/build_launcher.yml`
на каждый push в `main` собирает debug APK и выкладывает артефакт.

```bash
git clone https://github.com/azikaz808-droid/my-tv-launcher.git
cd my-tv-launcher
git add -A
git commit -m "feat: launch 2.0"
git push origin main
```

Артефакт: Actions → Build Launcher APK → Artifacts → `app-debug.apk`.

## Установка на приставку

```bash
adb install -r app-debug.apk
adb shell cmd package set-home-activity ru.azik.mytvlauncher/.MainActivity
```

`isDefault=true` проверяется так:

```bash
adb shell cmd package resolve-activity --brief android.intent.category.HOME
```

## Пульт с телефона

1. Телефон и приставка — в одной сети.
2. На приставке: ⚙ Настройки → строка «Пульт с телефона» (например `http://192.168.1.121:8080`).
3. Открыть этот адрес в браузере телефона.

Кнопки D-pad/OK отправляют `input keyevent` и требуют root-доступа (`su`). На этой приставке
`adbd` работает под root, но `/system/bin/su` для приложений заблокирован, поэтому D-pad может
быть недоступен — тогда сервер честно покажет «нет доступа». Home и громкость работают без root.

## Голосовой поиск

- Первый запуск: разрешение на микрофон.
- Распознавание идёт через `android.speech.RecognitionService` (на приставке это Google/katniss).
- SMARTTUBE получает `https://www.youtube.com/results?search_query=…`, Seena и Alpac — `ACTION_SEARCH`
  с extra `query`/`SearchManager.QUERY`.

## Обои

`Android/data/ru.azik.mytvlauncher/files/wallpapers/*.png|jpg|webp` — случайная картинка на старте:

```bash
adb push 1.jpg /sdcard/Android/data/ru.azik.mytvlauncher/files/wallpapers/
```

## Структура

```
app/src/main/java/ru/azik/mytvlauncher/
  MainActivity.kt          запуск HTTP-сервера, открытие приложений
  data/AppRepository.kt    список плиток и всех установленных приложений
  data/TilePrefs.kt        порядок и видимость плиток (SharedPreferences)
  data/WeatherProvider.kt  Open-Meteo: 7 дней, влажность/ветер/давление/осадки, кэш 10 минут
  data/CryptoProvider.kt   CoinGecko, кэш 5 минут
  data/NetworkStatus.kt    Wi-Fi / Ethernet / нет сети
  data/WallpaperProvider.kt случайные обои
  voice/                   SpeechRecognizer + маршрутизация запроса
  web/RemoteServer.kt      HTTP-пульт (ServerSocket, без зависимостей)
  ui/                      HomeScreen, AllAppsScreen, диалоги, Components (Liquid Glass)
```

## Ограничения

- Часть вещей (скрытие виджетов, обои) хранится в SharedPreferences и сбрасывается при
  переустановке с очисткой данных.
- D-pad с телефона требует root, которого нет у обычного приложения на этой прошивке.
- APK подписан debug-ключом из `app/keystore.jks` (PKCS12, alias `mytv`, пароль `mytv123`);
  ключ закоммичен осознанно, чтобы обновления ставились поверх.
