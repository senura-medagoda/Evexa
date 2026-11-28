# ============ Stage 1: build the jar ============
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Copy only what Maven needs to resolve dependencies first.
# Docker caches each step, so this slow download is reused until pom.xml changes.
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .
# Fix Windows line endings (if any) and make the wrapper executable.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
# Only a cache warm-up: the real resolution happens in the package step below.
RUN ./mvnw -B -ntp dependency:go-offline || true

COPY src src
RUN ./mvnw -B -ntp -DskipTests package

# ============ Stage 2: small runtime image ============
FROM eclipse-temurin:21-jre
WORKDIR /app

# curl is used by the health check; a dedicated non-root user runs the app.
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/* \
 && groupadd --system evexa \
 && useradd --system --gid evexa --no-create-home evexa

COPY --from=build /workspace/target/*.jar app.jar

USER evexa
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]