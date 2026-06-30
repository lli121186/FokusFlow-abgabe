FROM maven:3.9.4-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
WORKDIR /workspace/backend
# Build auth-service with its dependencies
RUN mvn -B -pl common-security,auth-service -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /workspace/backend/auth-service/target/auth-service-*.jar app.jar
EXPOSE 8081
# Force the Spring Boot app to run on 8081 inside the container to match docker-compose mapping
ENV JAVA_OPTS="-Dserver.port=8081"
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar app.jar"]
