# Stage 1: Build
# Uses the official Maven + JDK 21 image to compile and package the app
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

# Copy pom.xml first and resolve dependencies — this layer is cached
# unless pom.xml changes, so rebuilds after source-only changes are fast
COPY pom.xml .
RUN mvn dependency:resolve -B -q

# Copy source and build the JAR (skip tests — they run against a real DB separately)
COPY src src
RUN mvn clean package -DskipTests -B -q

# Stage 2: Runtime
# JRE only — no compiler, no Maven, no source code — much smaller image
FROM eclipse-temurin:21-jre
WORKDIR /app

# Run as non-root for security
RUN adduser --system --group appuser
USER appuser

COPY --from=builder /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-Duser.timezone=UTC", "-jar", "app.jar"]
