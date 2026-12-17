# Скриншоты Soroban Quest

Снимки сделаны на Pixel 7 с Android 17 и локальным backend Soroban Quest.

- [Вход](android/01-sign-in.png), [регистрация](android/02-registration.png)
- [Каталог](android/03-catalogue.png), [настройка тренировки](android/04-setup.png)
- [Задание](android/05-exercise.png), [проверенный ответ](android/06-feedback.png),
  [итог и разбор](android/07-result.png)
- [История](android/08-history.png), [прогресс](android/09-progress.png), [рейтинг](android/10-ranking.png)
- [Загрузка](android/11-loading.png), [таймаут и повтор ответа](android/12-network-error.png)
- [Флеш-анзан](android/13-flash-intro.png), [показ числа](android/14-flash-sequence.png),
  [подтверждение прерывания](android/15-abandon-confirmation.png), [прерванная тренировка](android/16-abandoned.png)

Android и iOS используют общий Compose UI. Для визуальной проверки iOS нужен
полный Xcode с iOS Simulator. В этом окружении доступна компиляция Kotlin-кода
под ARM64, а линковка приложения и запуск симулятора требуют Xcode.

Скриншот Android можно сохранить через Device Manager или командой
`adb exec-out screencap -p`. Для iOS Simulator используйте
`xcrun simctl io booted screenshot <путь.png>`.
