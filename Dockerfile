FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY common/pom.xml common/pom.xml
COPY order-service/pom.xml order-service/pom.xml
COPY inventory-service/pom.xml inventory-service/pom.xml
COPY payment-service/pom.xml payment-service/pom.xml
COPY sentinel-service/pom.xml sentinel-service/pom.xml
COPY common/src common/src
COPY order-service/src order-service/src
COPY inventory-service/src inventory-service/src
COPY payment-service/src payment-service/src
COPY sentinel-service/src sentinel-service/src
ARG MODULE
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -ntp -pl "$MODULE" -am -DskipTests package && cp "$MODULE/target/$MODULE-1.0.0.jar" /app/service.jar
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd -r -u 10001 sentinel
COPY --from=build /app/service.jar /app/service.jar
USER sentinel
ENTRYPOINT ["java","-jar","/app/service.jar"]
