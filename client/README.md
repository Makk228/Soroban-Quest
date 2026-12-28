# Клиент Soroban Quest

Тренажёр устного счёта для Android и iOS. Обе платформы используют одно приложение
на Compose Multiplatform и один REST-контракт [Soroban Quest](../docs/api.md).

## Backend и аккаунт

Из корня репозитория запустите backend лабораторных 2–3.

```bash
cd server
test -f .env || cp .env.example .env
# В .env задайте собственный SOROBAN_JWT_SECRET, минимум 32 байта.
docker compose up --build -d
curl -fsS http://localhost:8080/actuator/health
```

Для проверки изоляцию сервисов можно сверить по [корневому README](../README.md).
Альтернативный локальный запуск того же REST API — прежний монолит через
`docker compose -f docker-compose.monolith.yml up --build -d`.

На экране входа откройте «Адрес сервера». Введите базовый адрес со схемой
`http://` или `https://`. Суффикс `/api/v1` добавится автоматически.

| Где запущен клиент | Адрес при локальном backend на порту 8080 |
|---|---|
| Android Emulator | `http://10.0.2.2:8080` |
| iOS Simulator | `http://localhost:8080` |
| Физическое устройство | `http://<LAN-IP-компьютера>:8080` |

Для физического устройства подключите телефон и компьютер к одной сети,
откройте порт 8080 для устройства и на iOS разрешите доступ к локальной сети,
если система запросит его. Debug-сборки разрешают локальный HTTP.
Для удалённого backend используйте HTTPS с доверенным сертификатом.

Тестовый аккаунт создайте прямо в приложении через «Создать аккаунт». Подойдёт
уникальный адрес вида `student-04@example.com`, имя от 2 до 32 символов и
тестовый пароль с буквами и цифрами от 8 символов. Подтверждение почты не требуется.
Для демонстрации одного прогресса на двух устройствах войдите под тем же аккаунтом.

## Android

1. Установите Android Studio с поддержкой AGP 9.3, SDK Platform 37.1
   и Android SDK Build-Tools 37.0.0.
   Для запуска подойдёт эмулятор или телефон с Android 8.0 (API 26) и новее.
2. Откройте каталог `client` в Android Studio. Используйте JDK 21 для Gradle.
   При запуске из терминала задайте `ANDROID_HOME` или `sdk.dir` в `local.properties`.
3. Запустите конфигурацию `androidApp` или соберите и установите debug APK:

```bash
cd client
./gradlew :androidApp:assembleDebug
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

## iOS

1. Установите полный Xcode, образ iOS Simulator и JDK 21. Для симулятора нужен
   Mac с Apple Silicon. Проверенная конфигурация — Xcode 26.4.1 и iOS Simulator 26.4.
   Выберите полный Xcode как активный Developer Directory через Xcode → Settings →
   Locations. Альтернативно задайте `DEVELOPER_DIR` для команд в терминале.
2. Откройте `client/iosApp/SorobanQuest.xcodeproj`. Выберите схему `SorobanQuest`,
   iPhone Simulator и нажмите Run. Xcode вызывает Gradle для сборки исполняемого
   файла Kotlin/Native и упаковывает его в `SorobanQuest.app`.
3. Для своего iPhone укажите команду подписи в Signing & Capabilities, выберите
   устройство и запустите Debug. При необходимости подставьте уникальный Bundle ID.

Запуск сборки симулятора из терминала:

```bash
cd client
xcodebuild -project iosApp/SorobanQuest.xcodeproj -scheme SorobanQuest \
  -configuration Debug -destination 'generic/platform=iOS Simulator' build
```

Если Xcode 26.4.1 пишет «iOS 26.4 is not installed», сначала проверьте
`xcrun simctl list runtimes`. Если уже установлен runtime iOS 26.4
с номером сборки `23E244`, его можно сопоставить с SDK Xcode 26.4.1:

```bash
xcrun simctl runtime match set iphoneos26.4 23E244 --sdkBuild 23E252
```

## Устройство клиента

`mobile/src/commonMain` содержит экраны, состояние, проверки полей, модели JSON
и REST-клиент. Android предоставляет Activity и ViewModel. На iOS точка входа
и делегаты UIKit написаны на Kotlin в [IosMain.kt](mobile/src/iosMain/kotlin/com/sorobanquest/mobile/IosMain.kt).
Окно приложения содержит `ComposeUIViewController`.

Для навигации, кнопок, диалогов и ползунка используется [Calf](https://mohamedrejeb.github.io/Calf/).
На iOS панель вкладок и кнопка возврата используют UIKit с системным оформлением
Liquid Glass на iOS 26. На Android соответствующие компоненты используют Material 3.
Вкладка «Профиль» показывает данные аккаунта и статистику. Здесь можно перейти
к дневной цели и истории или выйти из аккаунта после подтверждения.

Обновление жестом доступно на всех пяти вкладках и в разборе ответов.
На iOS прокрутку и индикатор обновления обеспечивают `UIScrollView` и
`UIRefreshControl` из UIKit, на Android используется `PullToRefreshBox` из Material 3.
Обе реализации вызывают один метод `QuestController.refresh()`.
При переключении вкладок клиент повторно использует данные, полученные за
последние пять секунд. «Профиль» и «Прогресс» используют один ответ с данными
профиля. Жест обновления всегда запрашивает свежие данные.

Сетевой транспорт — Ktor с OkHttp на Android
и Darwin на iOS. [Документация Ktor](https://ktor.io/docs/client-engines.html).

При нажатии «Проверить ответ» `QuestController` фиксирует номер задания, число и
время решения, блокирует связанные действия и вызывает API. Только подтверждённый
ответ обновляет экран. Повтор после обрыва использует тот же запрос для того же
задания, а сервер возвращает сохранённый результат. Создание тренировки после
потери ответа проверяется через историю. Таймаут запроса — 12 секунд.

Android ViewModel хранит маршрут, ввод и операцию при пересоздании Activity.
На iOS этим состоянием владеет Compose-экран. На диск сохраняется только адрес
сервера. Если при запуске iOS передать адрес через `-soroban_server`, приложение
сохранит его сразу, ещё до первого входа. Для адреса, введённого вручную, нужен
успешный вход. После полного перезапуска нужно войти снова, а тренировку можно
продолжить из истории. При явном HTTP 401 клиент один раз обновляет токены.

В отладочной сборке iOS при подключении по USB адрес Mac в туннеле Xcode может
измениться. Локальная утилита на Mac может передать новый IPv6-адрес в файл
`Library/Caches/soroban-host-<идентификатор маршрута>.txt` в контейнере приложения.
Клиент читает файл перед запросом только для адресов отладочного туннеля
на порту 18086. Схема, порт и путь остаются прежними. Для обычного подключения
по Wi-Fi и для симулятора утилита не нужна.

[Сценарии для защиты](../USE_CASES.md) · [учебный пример KMP](https://github.com/wox-ty/kmp-demo)
