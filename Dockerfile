# ============================================================================
# FoodBridge – Multi-stage Docker build (Java 21 + Spring Boot + Frontend)
# ============================================================================

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Cache Maven dependencies first
COPY backend/pom.xml backend/pom.xml
RUN mvn -f backend/pom.xml dependency:go-offline -B

# Copy frontend assets & backend source (pom.xml bundles ../frontend into static/)
COPY frontend frontend
COPY backend/src backend/src
RUN mvn -f backend/pom.xml clean package -DskipTests -B

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

# Create non-root user and runtime directories for H2 data & image uploads
RUN groupadd --system spring && useradd --system --gid spring spring \
    && mkdir -p /app/data /app/uploads /app/extracted \
    && chown -R spring:spring /app

COPY --from=build --chown=spring:spring /workspace/backend/target/foodbridge-backend-1.0.0.jar /tmp/app.jar
RUN java -Djarmode=tools -jar /tmp/app.jar extract --destination /app/extracted \
    && rm -f /tmp/app.jar \
    && chown -R spring:spring /app/extracted

USER spring:spring
EXPOSE 10000

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-Xms128m", "-Xmx320m", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/extracted/app.jar"]
