# API ONLY (Spring Boot, no website). Render now uses the Dockerfile at the repository root,
# which also builds and includes the React UI. Keep this one for an API-only image.
# Build context is this folder (the one containing pom.xml).

# ---- build ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
# -DskipUi=true skips the Node/React build, so no hello-world folder is needed.
RUN mvn -B -Dmaven.test.skip=true -DskipUi=true package

# ---- run ----
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --create-home appuser
COPY --from=build /app/target/*.jar app.jar
USER appuser
EXPOSE 8080
# Keep the heap inside Render's small free-tier memory limit.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
