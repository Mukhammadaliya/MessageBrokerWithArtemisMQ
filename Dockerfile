FROM eclipse-temurin:21.0.7_6-jre-ubi9-minimal
WORKDIR /app
COPY /target/messagebroker.jar /app/messagebroker.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/messagebroker.jar"]