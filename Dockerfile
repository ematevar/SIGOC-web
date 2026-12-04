# Etapa 1: Build con Maven y Java 21
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
# Modelos faciales (verificados por SHA-256) antes del código para reutilizar la capa
COPY scripts/descargar-modelos-faciales.sh scripts/
RUN sh scripts/descargar-modelos-faciales.sh /app/models/face
COPY src ./src
RUN mvn clean package -DskipTests

# Etapa 2: Runtime ligero con JRE 21
FROM eclipse-temurin:21-jre
RUN groupadd --system --gid 10001 sigoc \
    && useradd --system --uid 10001 --gid sigoc --no-create-home --shell /usr/sbin/nologin sigoc
WORKDIR /app
COPY --chown=10001:10001 --from=build /app/target/*.jar app.jar
COPY --chown=10001:10001 --from=build /app/models/face ./models/face
ENV SIGOC_BIOMETRIA_MOTOR=opencv

# Render asigna dinámicamente la variable $PORT (por defecto 10000)
EXPOSE 10000
USER 10001:10001
ENTRYPOINT ["sh", "-c", "exec java -Dserver.port=${PORT:-10000} -jar app.jar"]
