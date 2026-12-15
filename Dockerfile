# syntax=docker/dockerfile:1

# ---------- Stage 1: build the jar ----------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Copy the Maven wrapper + pom first so dependency downloads are cached
# until pom.xml changes.
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw

COPY src src

# Tests are skipped here on purpose: they need Docker (Testcontainers),
# and CI already runs them. The cache mount keeps ~/.m2 between builds.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -DskipTests package

# ---------- Stage 2: small runtime image ----------
FROM eclipse-temurin:25-jre
WORKDIR /app

# Run as a non-root user (numeric id so Kubernetes can verify runAsNonRoot).
RUN groupadd --system --gid 10001 app \
 && useradd  --system --uid 10001 --gid app --no-create-home app

COPY --from=build /workspace/target/*.jar /app/app.jar

USER 10001:10001
EXPOSE 8080

# Size the heap from the container memory limit instead of a fixed -Xmx.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
