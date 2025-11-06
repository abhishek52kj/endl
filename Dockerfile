# =========================
# Stage 1: Build the Spring Boot Application
# =========================
FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /app

# Copy Maven wrapper and config first to leverage Docker layer caching
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .

# Cache dependencies for faster rebuilds (quiet for smaller logs)
RUN ./mvnw -q -DskipTests dependency:go-offline

# Copy sources and build
COPY src src
RUN ./mvnw -q clean package -DskipTests

# =========================
# Stage 2: Minimal Runtime Image
# =========================
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

# Create non-root user for better container security
RUN addgroup --system spring && adduser --system --ingroup spring spring
USER spring:spring

# Copy the fat jar from the builder stage
COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080

# Use env-driven JAVA_OPTS so compose/k8s can override without image rebuilds
# Default opts are set from docker-compose via environment: JAVA_OPTS
ENTRYPOINT ["sh","-c","java ${JAVA_OPTS} -jar /app/app.jar"]
