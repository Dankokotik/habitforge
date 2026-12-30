# Обидва базові образи мають варіанти для ARM64 (Oracle A1) і x86.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 habitforge && mkdir /data && chown habitforge /data
COPY --from=build /src/target/habitforge.jar /app.jar
USER habitforge
ENV HABITFORGE_DATA=/data JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50"
VOLUME /data
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
