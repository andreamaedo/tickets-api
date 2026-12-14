# Etapa 1: compila el proyecto con Maven
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q clean package -DskipTests

# Etapa 2: imagen liviana solo con el .jar
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/tickets-api.jar /app/tickets-api.jar
EXPOSE 8080
# Limita la memoria de Java para que quepa junto a RabbitMQ en la EC2
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "/app/tickets-api.jar"]
