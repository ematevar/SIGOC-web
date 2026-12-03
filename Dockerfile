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
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
COPY --from=build /app/models/face ./models/face
# La imagen usa el motor real; definir además SIGOC_BIOMETRIA_CLAVE en el despliegue
ENV SIGOC_BIOMETRIA_MOTOR=opencv

# Render asigna dinámicamente la variable $PORT (por defecto 10000)
EXPOSE 10000
ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT:-10000} -jar app.jar"]
