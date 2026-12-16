FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /app
# Espejo opcional de Maven Central (lo usa CI); sin el argumento no cambia nada.
ARG MAVEN_MIRROR
RUN if [ -n "$MAVEN_MIRROR" ]; then printf '<settings><mirrors><mirror><id>espejo-central</id><mirrorOf>central</mirrorOf><url>%s</url></mirror></mirrors></settings>' "$MAVEN_MIRROR" > "$MAVEN_HOME/conf/settings.xml"; fi
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates \
    && rm -rf /var/lib/apt/lists/*
RUN groupadd --system --gid 10001 sigoc \
    && useradd --system --uid 10001 --gid sigoc --no-create-home --shell /usr/sbin/nologin sigoc
WORKDIR /app
COPY --chown=10001:10001 --from=build /app/target/*.jar app.jar
# Dentro de la red de contenedores debe aceptar conexiones; Compose no publica el puerto.
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8085
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 CMD curl -fsS --max-time 4 http://localhost:8085/actuator/health || exit 1
USER 10001:10001
ENTRYPOINT ["java", "-Djava.awt.headless=true", "-jar", "app.jar"]
