FROM maven:3.9.4-eclipse-temurin-21 AS build
WORKDIR /workspace
# Copy the whole backend context so the parent POM and modules are available.
# This lets Maven build only the gateway module and its required modules.
COPY . .
WORKDIR /workspace/backend
RUN mvn -B -pl gateway-service -am -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
# Copy the built jar from the build stage
COPY --from=build /workspace/backend/gateway-service/target/gateway-service-*.jar app.jar
EXPOSE 8080
ENV JAVA_OPTS=""
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar app.jar"]
