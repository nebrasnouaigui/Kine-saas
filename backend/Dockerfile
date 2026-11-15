FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/kine-backend-*.jar app.jar
USER 1000
ENTRYPOINT ["java","-jar","/app/app.jar"]
