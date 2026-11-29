FROM eclipse-temurin:25-jre

WORKDIR /app
COPY samples/demo-modern-app/target/demo-modern-app-*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]