# Imagen en dos etapas: se compila con el JDK completo y se ejecuta con una imagen mínima (solo JRE).
FROM eclipse-temurin:21-jdk AS compilacion
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B -DskipTests package

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends wget && rm -rf /var/lib/apt/lists/* \
    && groupadd -r banca && useradd -r -g banca banca
WORKDIR /app
COPY --from=compilacion /app/target/core-bancario-*.jar app.jar
# Nunca se ejecuta como root
USER banca
EXPOSE 8081
HEALTHCHECK --interval=10s --timeout=3s --retries=12 CMD wget -qO- http://localhost:8081/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
