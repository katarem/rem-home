# syntax=docker/dockerfile:1

# rem-home: a single image with the Spring Boot backend and the React SPA it serves.
# Build stages run on the build platform (the jar is platform independent), so a multi-arch
# build only repeats the small runtime stage per target architecture.

# --- Stage 1: build the SPA -------------------------------------------------------------------
FROM --platform=$BUILDPLATFORM node:26.14.0-bookworm-slim AS frontend
# Node 26 no longer ships Corepack: install the pnpm version pinned in frontend/package.json.
RUN npm install --global pnpm@12.26.0
WORKDIR /workspace/frontend
COPY frontend/package.json frontend/pnpm-lock.yaml frontend/pnpm-workspace.yaml ./
RUN pnpm install --frozen-lockfile
COPY openapi/ /workspace/openapi/
COPY frontend/ ./
RUN pnpm build

# --- Stage 2: build the executable jar and extract its layers ---------------------------------
FROM --platform=$BUILDPLATFORM eclipse-temurin:25.0.5.1_2-jdk-noble AS backend
WORKDIR /workspace
# Gradle wrapper and build scripts first: dependencies are cached until they change.
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle/ gradle/
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src/ src/
COPY --from=frontend /workspace/frontend/dist/ frontend/dist/
ARG VERSION=0.0.0-SNAPSHOT
# -PskipFrontend packages the SPA built in stage 1 instead of running pnpm again.
RUN ./gradlew --no-daemon bootJar -PskipFrontend -Pversion="${VERSION}" \
    && java -Djarmode=tools -jar "build/libs/rem-home-${VERSION}.jar" \
        extract --layers --launcher --destination /extracted

# --- Stage 3: runtime -------------------------------------------------------------------------
FROM eclipse-temurin:25.0.5.1_2-jre-noble
LABEL org.opencontainers.image.title="rem-home" \
      org.opencontainers.image.description="Self-hosted homelab launcher that shows each user only the apps of their groups" \
      org.opencontainers.image.source="https://github.com/katarem/rem-home" \
      org.opencontainers.image.licenses="MIT"
# curl is only used by the HEALTHCHECK; it follows the base image's security updates (not pinned).
# hadolint ignore=DL3008
RUN apt-get update \
    && apt-get install --yes --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 remhome \
    && useradd --system --uid 10001 --gid remhome --no-create-home --home-dir /nonexistent \
        --shell /usr/sbin/nologin remhome
WORKDIR /app
# Layers ordered from least to most frequently changing.
COPY --from=backend /extracted/dependencies/ ./
COPY --from=backend /extracted/spring-boot-loader/ ./
COPY --from=backend /extracted/snapshot-dependencies/ ./
COPY --from=backend /extracted/application/ ./
ENV SPRING_PROFILES_ACTIVE=prod
USER 10001:10001
EXPOSE 8080
# Shell form on purpose: SERVER_SERVLET_CONTEXT_PATH is expanded each time the check runs.
# hadolint ignore=DL3025
HEALTHCHECK --interval=30s --timeout=5s --start-period=120s --start-interval=5s --retries=3 \
    CMD curl --fail --silent --show-error --output /dev/null \
        "http://localhost:8080${SERVER_SERVLET_CONTEXT_PATH:-}/actuator/health" || exit 1
# The JVM sizes its heap from the container memory limit; JAVA_TOOL_OPTIONS stays free for users.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "org.springframework.boot.loader.launch.JarLauncher"]
