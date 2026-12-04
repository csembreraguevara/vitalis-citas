# =====================================================================
# Imagen de producción de la API (Spring Boot 4.1 + Java 21)
# Etapa 1: Maven compila y empaqueta el JAR (mvn package).
# Etapa 2: solo el JRE y el JAR, con un usuario sin privilegios.
# Las pruebas se ejecutan antes, en la integración (mvn test); aquí se omiten
# porque la prueba de arranque necesita la base de datos.
# =====================================================================
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
# Primero solo el pom: Docker reutiliza la capa de dependencias si el código cambia.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests && cp target/vitalis-citas-api-*.jar /src/app.jar

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S vitalis && adduser -S vitalis -G vitalis \
    && apk add --no-cache wget tzdata
ENV TZ=America/Lima
WORKDIR /opt/vitalis
COPY --from=build /src/app.jar app.jar
RUN mkdir logs && chown vitalis:vitalis logs
USER vitalis
EXPOSE 8080
# La API está sana si responde el catálogo público.
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
  CMD wget -qO- http://localhost:8080/api/especialidades >/dev/null || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
