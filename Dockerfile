# syntax=docker/dockerfile:1

# ---------------------------------------------------------------------------
# SIGEA backend — production image.
#
# Build (from the `backend/` directory):
#   docker build -t sigea-backend .
#
# Run:
#   docker run --rm -p 8080:8080 \
#     -e SPRING_PROFILES_ACTIVE=prod \
#     -e DB_HOST=<render-db-host> -e DB_PORT=5432 -e DB_NAME=<render-db-name> \
#     -e DB_USER=<render-db-user> -e DB_PASSWORD=<render-db-password> \
#     -e FRONTEND_URL=https://<frontend-host>.onrender.com \
#     -e JWT_SECRET=<secret> -e OTP_HASH_SECRET=<secret> \
#     sigea-backend
#
# On Render the platform injects `PORT`; application.yml binds to ${PORT:8080}.
# ---------------------------------------------------------------------------

# ---------------------------------------------------------------------------
# Stage 1: build the executable fat jar with Maven.
# ---------------------------------------------------------------------------
FROM eclipse-temurin:21-jdk-jammy AS build

WORKDIR /workspace

# Resolve dependencies first so the heavy layer stays cached while the source changes.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw --no-transfer-progress -q dependency:go-offline

COPY src/ src/

# Skip tests: they run against Testcontainers and need a Docker daemon, not the build image.
RUN ./mvnw --no-transfer-progress -q -DskipTests package \
    && JAR=$(find target -maxdepth 1 -name '*.jar' ! -name '*.original' | head -n 1) \
    && test -n "$JAR" \
    && cp "$JAR" /workspace/app.jar

# ---------------------------------------------------------------------------
# Stage 2: minimal runtime.
# ---------------------------------------------------------------------------
FROM eclipse-temurin:21-jre-jammy AS runtime

# curl is used by the local HEALTHCHECK against /actuator/health.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# Non-root user; the image stays portable and the uploads directory stays writable.
RUN useradd --system --create-home --shell /usr/sbin/nologin sigea
WORKDIR /app

COPY --from=build /workspace/app.jar ./app.jar

# Mount point for the persistent disk used by the delivery attachments
# (SIGEA_STORAGE_LOCATION points here; Render disks attach at a known path).
RUN mkdir -p /app/uploads && chown -R sigea:sigea /app
USER sigea

EXPOSE 8080

# Render injects PORT; the default keeps local runs working without it.
ENV PORT=8080 \
    SIGEA_STORAGE_LOCATION=/app/uploads

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
  CMD curl -fsS "http://127.0.0.1:${PORT:-8080}/actuator/health" || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
