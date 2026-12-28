# syntax=docker/dockerfile:1
# --- Этап сборки: компилируем fat-jar внутри образа, чтобы сборка была воспроизводимой ---
FROM eclipse-temurin:21-jdk-jammy AS build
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
COPY platform platform
COPY services services

RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon :bootstrap:bootJar -x test

# --- Этап запуска: только JRE и собранный jar ---
RUN jlink --add-modules java.se,jdk.unsupported,jdk.crypto.ec,jdk.management,jdk.naming.dns,jdk.security.auth,jdk.net --strip-debug --no-header-files --no-man-pages --output /opt/runtime
FROM debian:bookworm-slim
COPY --from=build /opt/runtime /opt/java
ENV JAVA_HOME=/opt/java
ENV PATH="/opt/java/bin:${PATH}"
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates libstdc++6 zlib1g && rm -rf /var/lib/apt/lists/*
RUN groupadd --system soroban && useradd --system --gid soroban soroban
WORKDIR /app
COPY --from=build /workspace/bootstrap/build/libs/soroban-quest-server.jar app.jar
USER soroban
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
