# syntax=docker/dockerfile:1
# Imaginea backend-ului Spring Boot. Imaginile de bază au și variantă arm64 (VM-ul Oracle Ampere).

# --- Build ---
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY backend/pom.xml .
COPY backend/src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q clean package -DskipTests

# --- Runtime ---
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN groupadd --system app && useradd --system --gid app --no-create-home app \
    && mkdir -p /app/logs /app/data \
    && chown -R app:app /app
COPY --from=build --chown=app:app /app/target/*.jar app.jar
USER app
EXPOSE 8080
# Heap-ul se adaptează la limita de memorie a containerului (mem_limit din docker-compose).
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
