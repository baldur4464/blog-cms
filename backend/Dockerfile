# Build-Kontext: Repository-Wurzel (docker build -f backend/Dockerfile .)

# ── 1. Mitgeliefertes Default-Theme bauen (ADR-023 Kapitel 6) ──────────────
# Build-Stufen laufen auf der Plattform des Build-Rechners (keine Emulation, ADR-025 Kapitel 6)
FROM --platform=$BUILDPLATFORM node:22-alpine AS theme
WORKDIR /src

COPY package.json package-lock.json ./
COPY packages/theme-kit/package.json packages/theme-kit/
# Ziel des Kommandos blog-cms-theme: muss bei npm ci existieren, sonst wird es nicht verlinkt
COPY packages/theme-kit/bin packages/theme-kit/bin
COPY themes/default/package.json themes/default/
RUN npm ci --no-audit --no-fund

COPY packages ./packages
COPY themes ./themes
RUN npm run package -w @blog-cms/theme-default -- --out /out

# ── 2. Backend bauen, Theme-ZIP als Ressource ─────────────────────────────
FROM --platform=$BUILDPLATFORM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /build

RUN apk add --no-cache maven

COPY backend/pom.xml .
RUN mvn -q -B dependency:go-offline

COPY backend/src ./src
COPY --from=theme /out/*.zip src/main/resources/bundled-themes/
# Version für das Manifest; leer = Version aus der pom.xml
ARG VERSION=""
RUN mvn -q -B package -DskipTests ${VERSION:+-Dcms.version=$VERSION}

# ── 3. Laufzeit ────────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --from=builder /build/target/*.jar app.jar

# storage/ enthält Medien und installierte Themes (Volume)
RUN mkdir -p /app/storage && chown -R appuser:appgroup /app

USER appuser

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
