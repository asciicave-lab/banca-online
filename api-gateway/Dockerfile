# Se construye desde la raíz del repositorio (necesita también la carpeta frontend).

# 1) Web en Lit → archivos estáticos
FROM node:24-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2) Gateway en Java
FROM eclipse-temurin:21-jdk AS compilacion
WORKDIR /app
COPY api-gateway/.mvn .mvn
COPY api-gateway/mvnw api-gateway/pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY api-gateway/src src
RUN ./mvnw -q -B -DskipTests package

# 3) Imagen final: gateway + web
FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends wget && rm -rf /var/lib/apt/lists/* \
    && groupadd -r banca && useradd -r -g banca banca
WORKDIR /app
COPY --from=compilacion /app/target/api-gateway-*.jar app.jar
COPY --from=web /web/dist ./web
USER banca
EXPOSE 8080
ENV SPRING_WEB_RESOURCES_STATIC_LOCATIONS=file:/app/web/
HEALTHCHECK --interval=10s --timeout=3s --retries=12 CMD wget -qO- http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
