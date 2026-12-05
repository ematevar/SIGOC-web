FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jre
RUN groupadd --system --gid 10001 sigoc \
    && useradd --system --uid 10001 --gid sigoc --no-create-home --shell /usr/sbin/nologin sigoc
WORKDIR /app
RUN mkdir data && chown 10001:10001 data
COPY --chown=10001:10001 --from=build /app/target/*.jar app.jar
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8086
USER 10001:10001
ENTRYPOINT ["java", "-jar", "app.jar"]
