FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jre
RUN groupadd --system --gid 10001 sigoc \
    && useradd --system --uid 10001 --gid sigoc --no-create-home --shell /usr/sbin/nologin sigoc
WORKDIR /app
COPY --chown=10001:10001 --from=build /app/target/*.jar app.jar
# Dentro de la red de contenedores debe aceptar conexiones; Compose no publica el puerto.
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8085
USER 10001:10001
ENTRYPOINT ["java", "-Djava.awt.headless=true", "-jar", "app.jar"]
