# Build-Kontext: Repository-Wurzel (docker build -f backend/Dockerfile .)
#
# Image ghcr.io/<owner>/blog-cms: Backend, Admin unter /admin und Default-Theme (ADR-026 Kapitel 3)

# ── 1. Mitgeliefertes Default-Theme bauen (ADR-023 Kapitel 6) ──────────────
# Build-Stufen laufen auf der Plattform des Build-Rechners (keine Emulation, ADR-025 Kapitel 6)
FROM --platform=$BUILDPLATFORM node:22-alpine AS theme
WORKDIR /src

COPY package.json package-lock.json ./
COPY packages/theme-kit/package.json packages/theme-kit/
COPY packages/create-blog-cms-theme/package.json packages/create-blog-cms-theme/
# Ziel des Kommandos blog-cms-theme: muss bei npm ci existieren, sonst wird es nicht verlinkt
COPY packages/theme-kit/bin packages/theme-kit/bin
COPY themes/default/package.json themes/default/
RUN npm ci --no-audit --no-fund

COPY packages ./packages
COPY themes ./themes
RUN npm run package -w @blog-cms/theme-default -- --out /out

# ── 2. Admin bauen (vite base /admin/) ─────────────────────────────────────
FROM --platform=$BUILDPLATFORM node:22-alpine AS admin
WORKDIR /src

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY frontend/ .
RUN npm run build

# ── 3. Backend bauen, Theme-ZIP und Admin als Ressourcen ──────────────────
FROM --platform=$BUILDPLATFORM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /build

RUN apk add --no-cache maven

COPY backend/pom.xml .
RUN mvn -q -B dependency:go-offline

COPY backend/src ./src
COPY --from=theme /out/*.zip src/main/resources/bundled-themes/
# config.js liefert das Backend selbst aus (AdminUiController)
COPY --from=admin /src/dist src/main/resources/admin/
RUN rm -f src/main/resources/admin/config.js
# Version für das Manifest; leer = Version aus der pom.xml
ARG VERSION=""
RUN mvn -q -B package -DskipTests ${VERSION:+-Dcms.version=$VERSION}

# ── 4. Laufzeit ────────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --from=builder /build/target/*.jar app.jar

# storage/ enthält Medien und installierte Themes (Volume)
RUN mkdir -p /app/storage && chown -R appuser:appgroup /app

USER appuser

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health > /dev/null || exit 1

# Heap passt sich dem Speicherlimit des Containers an; eigene Optionen über JAVA_OPTS
ENV JAVA_OPTS=""
# Argumente von "docker run" gehen an Spring Boot (z. B. --server.port=8081)
ENTRYPOINT ["sh", "-c", "exec java -XX:MaxRAMPercentage=75 $JAVA_OPTS -jar app.jar \"$@\"", "sh"]
