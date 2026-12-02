# The whole app in one image: the React UI (hello-world) is built and bundled into the Spring Boot
# JAR, so the website and the API share one address. Same origin means no CORS, and the staff
# login cookie works in every browser (including Safari on iPhone).
#
# Build context: the repository root (this folder).

# ---- 1. build the React UI ----
FROM node:20-alpine AS ui
WORKDIR /ui
# Dependencies first, so this slow step is cached until package-lock.json changes.
COPY hello-world/package.json hello-world/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY hello-world/ ./
RUN npm run build

# ---- 2. build the Spring Boot JAR, with the UI inside ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY mobile-shop-repair/mobile-shop-repair/pom.xml .
# Download the Maven dependencies in their own layer, so they are cached until pom.xml changes.
# Without this, every code change downloads all of them again. "|| true": if some plugin is
# missed here, the package step below simply downloads it.
RUN mvn -B -q -DskipUi=true dependency:go-offline || true
COPY mobile-shop-repair/mobile-shop-repair/src ./src
# The UI built in stage 1 becomes the static files Spring Boot serves.
COPY --from=ui /ui/dist ./src/main/resources/static
# -DskipUi=true: the UI is already built above, so Maven does not need Node.
RUN mvn -B -Dmaven.test.skip=true -DskipUi=true package

# ---- 3. run ----
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --create-home appuser
COPY --from=build /app/target/*.jar app.jar
USER appuser
EXPOSE 8080
# Tuned for Render's free tier (512 MB memory, a small share of one CPU):
#  - MaxRAMPercentage=60 leaves room for non-heap memory, so the container is not killed.
#  - SerialGC and smaller thread stacks use less memory than the defaults.
#  - TieredStopAtLevel=1 compiles less while starting, so the app opens its port sooner.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-XX:+UseSerialGC", "-Xss512k", "-XX:TieredStopAtLevel=1", "-jar", "app.jar"]
