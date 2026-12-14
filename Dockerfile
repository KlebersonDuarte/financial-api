# ---- financial-api ----

# 1) Build: Maven + JDK compile the project into a single runnable jar
FROM maven:3.10.0-eclipse-temurin-25 AS build
WORKDIR /build

# Dependencies first, so Docker reuses this (slow) layer while only the code changes
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q -DskipTests package

# 2) Run: only a JRE and the jar (much smaller image)
FROM eclipse-temurin:25-jre
WORKDIR /app

# curl is used by the compose healthcheck; the JRE image does not ship it
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# Never run as root inside the container
RUN useradd --system --create-home appuser
COPY --from=build /build/target/financial-api.jar app.jar
USER appuser

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
