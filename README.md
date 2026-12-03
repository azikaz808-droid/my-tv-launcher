# MyTV Launcher

Кастомный лаунчер для Android TV (Tanix W2, Android 11) в стиле «Liquid Glass» / Apple TV:
виджеты, голосовой поиск, пульт с телефона через браузер и запуск трансляции (Cast).

## Что умеет (версия 2.2)

- **Главный экран**: горизонтальная карусель широких плиток-иконок (`LazyRow`) у нижнего края,
  плавный фокус для D-pad, стеклянные поверхности с рамкой и подсветкой.
- **Верхняя панель**: три одинаковых квадратных стеклянных кнопки — микрофон (голосовой поиск),
  сеть (Wi-Fi / Ethernet-кабель, клик открывает настройки) и шестерёнка.
- **Все приложения**: сетка (`LazyVerticalGrid`) в том же стиле, с кнопкой «Назад».
- **Виджеты** (можно скрыть в настройках ⚙): занимают всю ширину экрана, выровнены по центру:
  - часы ~90sp и дата;
  - погода на 7 дней, Open-Meteo, Смоленск: температура, влажность, ветер (м/с),
    давление (мм рт. ст.), вероятность осадков по дням;
  - крипта CoinGecko: BTC, ETH, VET, ETHFI, ENA, VTHO, DOGE, XMR (USD, по правому краю)
    и кросс-курс VTHO/VET;
  - индикатор сети: Wi-Fi/LAN (при Ethernet — иконка кабеля), клик открывает настройки Wi-Fi.
- **Плитки**: долгое нажатие OK с пульта (600 мс) — меню «Скрыть / Влево / Вправо»; в настройках
  есть полноценный редактор с галочками и стрелками. Порядок и видимость хранятся в
  SharedPreferences (`launcher_tiles`).
- **Обои**: случайная картинка из `Android/data/ru.azik.mytvlauncher/files/wallpapers/`,
  обновляется при каждом возврате на рабочий стол; если папка пуста — градиент с сеткой.
- **Голосовой поиск**: `SpeechRecognizer` + полупрозрачный оверлей; при нескольких поисковиках
  показывается меню «SmartTube / Seena / Alpac», иначе запрос сразу уходит в доступный.
- **Пульт с телефона**: встроенный HTTP-сервер на порту 8080, адрес показывается в настройках;
  HTML-страница с D-pad, OK, Назад, Домой и громкостью (столбиком).
  Громкость и «Домой» работают всегда; D-pad/OK — когда активен лаунчер (для инъекции в чужие
  приложения нужен root, которого на приставке для приложений нет).
- **Трансляция**: плитка «Трансляция» запускает системный Miracast (`com.droidlogic.miracast`).

## Сборка

Только GitHub Actions (Android Studio не нужна): workflow `.github/workflows/build_launcher.yml`
на каждый push в `main` собирает debug APK и выкладывает артефакт.

```bash
git clone https://github.com/azikaz808-droid/my-tv-launcher.git
cd my-tv-launcher
git pull
# ... правки ...
git add -A
git commit -m "feat: ..."
git push origin main
```

APK: во вкладке Actions → последний run → артефакт `my-tv-launcher-debug` →
`app-debug.apk`. Установка: `adb install -r app-debug.apk`.

## Подпись

Debug-сборки подписаны постоянным ключом `app/keystore.jks` (PKCS12, alias `mytv`,
пароли `mytv123`), поэтому `adb install -r` обновляет приложение без uninstall.

## Структура

```
app/src/main/java/ru/azik/mytvlauncher/
  MainActivity.kt            — хост Compose + запуск HTTP-сервера
  data/AppRepository.kt      — список приложений, пакеты-таргеты, иконки
  data/TilePrefs.kt          — порядок/видимость плиток
  data/WeatherProvider.kt    — Open-Meteo (7 дней + детали)
  data/CryptoProvider.kt     — CoinGecko (8 монет + VTHO/VET)
  data/WallpaperProvider.kt  — случайные обои из папки
  data/NetworkStatus.kt      — Wi-Fi / Ethernet
  voice/…                    — распознавание речи и диспетчер поиска
  web/RemoteServer.kt        — HTTP-пульт (страница + key/home/vol/back)
  ui/HomeScreen.kt           — главный экран
  ui/AllAppsScreen.kt        — сетка всех приложений
  ui/Components.kt           — GlassSurface, FocusPill, AppTile
  ui/Icons.kt                — векторные иконки (mic/wifi/gear/cable/cast/grid)
  ui/SettingsDialog.kt       — настройки, редактор плиток
  ui/VoiceOverlay.kt         — оверлей «Слушаю…»
```

## Ограничения

- Инъекция клавиш из приложения в чужие окна невозможна без root: `/system` смонтирован ro,
  `su` для приложений возвращает 255. Поэтому Web Remote управляет D-pad только в лаунчере.
- Погода/крипта требуют интернета; кэш — 10 и 5 минут соответственно.
- Видео в SmartTube/Televizo не попадает на скриншоты (защищённая surface) — это нормально.

## Версия 2.3.0 — Web Remote 2.0 и свои плитки

- **Пульт с телефона**: страница `http://<ip>:8080` получила режим «Курсор» —
  служба доступности `RemoteInputService` рисует круг поверх любого приложения,
  двигает его стрелками и делает тап/свайп (без root). D-pad по-прежнему работает
  только в лаунчере: Android не даёт приложению без root вставлять клавиши в чужие окна.
- **Голос с телефона**: кнопка «🎙 Сказать» распознаёт речь в браузере
  (`webkitSpeechRecognition`, Chrome) и отправляет текст на ТВ — открывается
  SmartTube/Seena/Alpac с результатами. Если браузер не умеет микрофон, есть поле ввода.
- **Любые плитки**: в редакторе появилась кнопка «➕ Добавить приложение» — можно
  добавить в карусель любое установленное приложение, а не только менять местами
  готовые. Свои плитки можно убрать кнопкой «✕».
- **Лаунчер закреплён**: стоковые Home-приложения (`com.oranth.tvlauncher`,
  `com.oranth.homepicker`, `com.google.android.tvlauncher`, `com.google.android.leanbacklauncher`)
  отключены, `cmd package resolve-activity HOME` указывает на `ru.azik.mytvlauncher`.
- **Чистка**: отключены телеметрия/реклама/апдейтеры Tanix, музыка/камера/галерея,
  дубли файловых менеджеров. Список — в `playlist/`-репозитории не хранится,
  команды отката: `pm enable <package>`.
