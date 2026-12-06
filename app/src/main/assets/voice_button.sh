#!/system/bin/sh
# Симуляция физической кнопки голосового поиска.
#
# На этой прошивке (X96, Android 14) пользовательская кнопка пульта не
# доходит до приложения: её забирает PhoneWindowManager и передаёт
# системному ассистенту. Мы поднимаем MainActivity, ждём и эмулируем
# штатное нажатие SEARCH (84) — оно приходит в лаунчер как обычное
# событие (deviceId=-1) и открывает оверлей «как экранная кнопка».
#
# Запуск: su 0 sh /data/data/ru.azik.mytvlauncher/files/voice_button.sh

sleep 0.8
input keyevent KEYCODE_SEARCH
