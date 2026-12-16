# Etapa 1: Build con Maven y Java 21
FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /app
# Espejo opcional de Maven Central (lo usa CI); sin el argumento no cambia nada.
ARG MAVEN_MIRROR
RUN if [ -n "$MAVEN_MIRROR" ]; then printf '<settings><mirrors><mirror><id>espejo-central</id><mirrorOf>central</mirrorOf><url>%s</url></mirror></mirrors></settings>' "$MAVEN_MIRROR" > "$MAVEN_HOME/conf/settings.xml"; fi
COPY pom.xml .
# Modelos faciales (verificados por SHA-256) antes del código para reutilizar la capa
COPY scripts/descargar-modelos-faciales.sh scripts/
RUN sh scripts/descargar-modelos-faciales.sh /app/models/face
COPY src ./src
RUN mvn clean package -DskipTests

# Etapa 2: Runtime ligero con JRE 21
FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates \
    && rm -rf /var/lib/apt/lists/*
RUN groupadd --system --gid 10001 sigoc \
    && useradd --system --uid 10001 --gid sigoc --no-create-home --shell /usr/sbin/nologin sigoc
WORKDIR /app
COPY --chown=10001:10001 --from=build /app/target/*.jar app.jar
COPY --chown=10001:10001 --from=build /app/models/face ./models/face
ENV SIGOC_BIOMETRIA_MOTOR=opencv

# Render asigna dinámicamente la variable $PORT (por defecto 10000)
EXPOSE 10000
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 CMD if [ -r /run/sigoc-tls/server.crt ]; then curl -fsS --max-time 4 --cacert /run/sigoc-tls/server.crt https://localhost:${PORT:-10000}/actuator/health; else curl -fsS --max-time 4 http://localhost:${PORT:-10000}/actuator/health; fi
USER 10001:10001
ENTRYPOINT ["sh", "-c", "exec java -Dserver.port=${PORT:-10000} -jar app.jar"]
