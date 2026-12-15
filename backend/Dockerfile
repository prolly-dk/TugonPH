FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY backend/pom.xml .
RUN mvn -B dependency:go-offline

COPY backend/src ./src

# Include frontend files
COPY index.html ./src/main/resources/static/index.html
COPY assets ./src/main/resources/static/assets
COPY css ./src/main/resources/static/css
COPY js ./src/main/resources/static/js
COPY lang ./src/main/resources/static/lang
COPY pages ./src/main/resources/static/pages

RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]