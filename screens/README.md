# Скриншоты Soroban Quest

## Android

Снимки сделаны на Pixel 7 с Android 17 и локальным backend Soroban Quest.

- [Вход](android/01-sign-in.png), [регистрация](android/02-registration.png)
- [Каталог](android/03-catalogue.png), [настройка тренировки](android/04-setup.png)
- [Задание](android/05-exercise.png), [проверенный ответ](android/06-feedback.png),
  [итог и разбор](android/07-result.png)
- [История](android/08-history.png), [прогресс](android/09-progress.png), [рейтинг](android/10-ranking.png)
- [Загрузка](android/11-loading.png), [таймаут и повтор ответа](android/12-network-error.png)
- [Флеш-анзан](android/13-flash-intro.png), [показ числа](android/14-flash-sequence.png),
  [подтверждение прерывания](android/15-abandon-confirmation.png), [прерванная тренировка](android/16-abandoned.png)

## iOS

Снимки сделаны на iPhone 17 в iOS Simulator 26.4 с тем же локальным backend.

- [Вход](ios/01-sign-in.png), [регистрация](ios/02-registration.png)
- [Каталог](ios/03-catalogue.png), [настройка тренировки](ios/04-setup.png)
- [Задание](ios/05-exercise.png), [таймаут с сохранённым ответом](ios/12-network-error.png)

Android и iOS используют общий Compose UI. Полный набор снимков с итогами,
историей, прогрессом и рейтингом для iOS ещё предстоит снять.

Скриншот Android можно сохранить через Device Manager или командой
`adb exec-out screencap -p`. Для iOS Simulator используйте
`xcrun simctl io booted screenshot <путь.png>`.
