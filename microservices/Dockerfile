FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN mvn -B -ntp -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S skim && adduser -S -G skim skim
WORKDIR /app
COPY --from=build /src/*/target/*.jar /app/
USER skim
ENTRYPOINT ["java", "-jar"]
CMD ["config-server.jar"]
