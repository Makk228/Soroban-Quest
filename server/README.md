# Сервер Soroban Quest

Актуальная архитектура, запуск и проверка лабораторных 2–3 описаны
в [корневом README](../README.md).

```bash
cp .env.example .env
# Укажите случайный SOROBAN_JWT_SECRET длиной минимум 32 байта.
docker compose up --build -d
```

REST и Swagger доступны через gateway на порту 8080. Четыре бизнес-сервиса,
четыре отдельные БД и Kafka запускаются той же командой.

Код бизнес-логики: `modules/*/internal/application` и `internal/domain`.
Внешние контроллеры: `api/rest`. Межсервисные клиенты, серверы и Kafka: `platform`.
Точки входа и Dockerfile: `services/*`. Контракт gRPC: `contracts/soroban.proto`.

Для прежнего монолита используйте `docker compose -f docker-compose.monolith.yml up --build`.
