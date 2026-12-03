# syntax=docker/dockerfile:1
# --- Этап сборки: компилируем fat-jar внутри образа, чтобы сборка была воспроизводимой ---
FROM bellsoft/liberica-openjdk-debian:21-slim AS build
WORKDIR /workspace

# Сначала только файлы сборки — слой с зависимостями переиспользуется между сборками
COPY gradlew gradlew
COPY gradle gradle
COPY settings.gradle.kts build.gradle.kts gradle.properties ./
RUN --mount=type=cache,target=/root/.gradle chmod +x gradlew && ./gradlew --no-daemon --version > /dev/null

COPY shared shared
COPY modules modules
COPY api api
COPY bootstrap bootstrap

RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon :bootstrap:bootJar -x test

# --- Этап запуска: только JRE и собранный jar ---
FROM bellsoft/liberica-openjre-debian:21-slim
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates && rm -rf /var/lib/apt/lists/*
RUN groupadd --system soroban && useradd --system --gid soroban soroban
WORKDIR /app
COPY --from=build /workspace/bootstrap/build/libs/soroban-quest-server.jar app.jar
USER soroban
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
