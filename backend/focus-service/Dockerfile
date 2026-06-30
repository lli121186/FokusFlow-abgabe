FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
WORKDIR /workspace/backend
# Build focus-service with its dependencies
RUN mvn -B -pl common-security,focus-service -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /workspace/backend/focus-service/target/focus-service-*.jar app.jar
EXPOSE 8084
ENV JAVA_OPTS="-Dserver.port=8084"
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar app.jar"]
