# Скриншоты Soroban Quest

## Android

Снимки сделаны на Pixel 7 с Android 17 и локальным backend Soroban Quest.
Снимки Android относятся к предыдущей версии интерфейса. В текущей сборке
для обновления потяните список вниз. Личный кабинет открывается на вкладке «Профиль».

- [Вход](android/01-sign-in.png), [регистрация](android/02-registration.png)
- [Каталог](android/03-catalogue.png), [настройка тренировки](android/04-setup.png)
- [Задание](android/05-exercise.png), [проверенный ответ](android/06-feedback.png),
  [итог и разбор](android/07-result.png)
- [История](android/08-history.png), [прогресс](android/09-progress.png), [рейтинг](android/10-ranking.png)
- [Загрузка](android/11-loading.png), [таймаут и повтор ответа](android/12-network-error.png)
- [Флеш-анзан](android/13-flash-intro.png), [показ числа](android/14-flash-sequence.png),
  [подтверждение прерывания](android/15-abandon-confirmation.png), [прерванная тренировка](android/16-abandoned.png)

## iOS

Обновлённые экраны сняты на iPhone 13 в iOS Simulator 26.4. Для экранов задания
и истории использованы тестовые данные, чтобы показать все три статуса тренировок.

- [Вход](ios/01-sign-in.png), [регистрация](ios/02-registration.png)
- [Каталог](ios/03-catalogue.png), [настройка тренировки](ios/04-setup.png)
- [Задание и кнопка прерывания](ios/05-exercise.png)
- [История](ios/08-history.png), [прогресс](ios/09-progress.png), [рейтинг](ios/10-ranking.png)
- [Личный кабинет](ios/18-profile.png), [подтверждение выхода](ios/19-confirm.png)
- [Системный индикатор обновления iOS](ios/20-native-refresh.png)
- [Ошибка обновления истории и подсказка для повтора](ios/17-refresh-error.png)

Снимок [таймаута с сохранённым ответом](ios/12-network-error.png)
показывает предыдущую версию интерфейса.

Чтобы вернуться к каталогу, откройте первую вкладку. На экране настройки
упражнения нажмите стрелку вверху слева. Выход из аккаунта находится в личном кабинете.

Скриншот Android можно сохранить через Device Manager или командой
`adb exec-out screencap -p`. Для iOS Simulator используйте
`xcrun simctl io booted screenshot <путь.png>`.
