# syntax=docker/dockerfile:1
#
# Production image for the API: a multi-stage build.
#
#   1. build    - full JDK + Gradle: compile, run DGS codegen, package the Spring Boot jar
#   2. extract  - split the jar into layers (dependencies change rarely, our code often)
#   3. runtime  - JRE only, non-root user, just the extracted layers
#
# Only the last stage becomes the image. The JDK, Gradle, sources and build caches
# stay behind in the earlier stages.
#
# Build:  docker build -t shows-dgs-api server/
# Run:    see "Production images" in the README

# ------------------------------------------------------------------ 1. build
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Build files first, sources second: Docker caches each step, so a change in src/
# doesn't invalidate the step that resolves dependencies.
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle/ gradle/

# --mount=type=cache keeps Gradle's download cache between builds on this machine
# (BuildKit, Docker Desktop's default builder), without putting it in the image.
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew dependencies --no-daemon --quiet > /dev/null

COPY src/ src/

# Tests are skipped here: they need the Postgres database, and they run in CI
# before an image is built. bootJar also runs DGS codegen (generateJava) first.
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew bootJar --no-daemon -x test \
 && cp "$(find build/libs -name '*.jar' ! -name '*-plain.jar')" application.jar

# ------------------------------------------------------------------ 2. extract
FROM eclipse-temurin:21-jre AS extract
WORKDIR /extract
COPY --from=build /workspace/application.jar application.jar

# Spring Boot's "tools" jar mode unpacks the jar into layer folders:
#   dependencies/  spring-boot-loader/  snapshot-dependencies/  application/
RUN java -Djarmode=tools -jar application.jar extract --layers --destination extracted

# ------------------------------------------------------------------ 3. runtime
FROM eclipse-temurin:21-jre AS runtime

# Never run as root inside the container.
RUN groupadd --system spring && useradd --system --gid spring --no-create-home spring

WORKDIR /app

# One COPY per layer, least-often-changed first. A code-only change rebuilds and
# re-uploads just the last layer (our classes, ~hundreds of KB), not the ~100 MB of
# libraries above it.
COPY --from=extract /extract/extracted/dependencies/ ./
COPY --from=extract /extract/extracted/spring-boot-loader/ ./
COPY --from=extract /extract/extracted/snapshot-dependencies/ ./
COPY --from=extract /extract/extracted/application/ ./

USER spring

# The JVM reads the container's memory limit; let the heap use most of it.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "application.jar"]
