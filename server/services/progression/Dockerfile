# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.gradle chmod +x gradlew && ./gradlew --no-daemon :services:gateway:bootJar :services:identity:bootJar :services:training:bootJar :services:progression:bootJar :services:leaderboard:bootJar
RUN jlink --add-modules java.se,jdk.unsupported,jdk.crypto.ec,jdk.management,jdk.naming.dns,jdk.security.auth,jdk.net --strip-debug --no-header-files --no-man-pages --output /opt/runtime
FROM debian:bookworm-slim
COPY --from=build /opt/runtime /opt/java
ENV JAVA_HOME=/opt/java
ENV PATH="/opt/java/bin:${PATH}"
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates libstdc++6 zlib1g && rm -rf /var/lib/apt/lists/*
RUN groupadd --system soroban && useradd --system --gid soroban soroban
WORKDIR /app
COPY --from=build /workspace/services/progression/build/libs/app.jar /app/app.jar
USER soroban
EXPOSE 8080 9090
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
