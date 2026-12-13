# Multi-stage build for SecureVault Enterprise Platform
FROM maven:3.9-eclipse-temurin-25-alpine AS build
WORKDIR /workspace

COPY pom.xml ./
RUN mvn dependency:go-offline -B

COPY src/ src/
RUN mvn package -DskipTests -B

FROM eclipse-temurin:25-jre-alpine AS runtime
WORKDIR /app

# Create non-root service account and externalized vault storage directories
RUN addgroup -S securevault && adduser -S securevault -G securevault \
    && mkdir -p /app/keys /app/encrypted-uploads /app/decrypted-uploads /app/chunk-uploads \
    && chown -R securevault:securevault /app

COPY --from=build /workspace/target/*.jar /app/securevault.jar
RUN chown securevault:securevault /app/securevault.jar

USER securevault:securevault
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD sh -c 'wget -q --spider "http://localhost:${PORT:-8080}/login.html" || exit 1'

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/securevault.jar"]
