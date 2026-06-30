FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
# Copy full backend context so the parent POM and modules are available
COPY . .
WORKDIR /workspace/backend
# Build/install reactor artifacts required by notification-service into local repo
RUN mvn -B -pl notification-service -am -Dmaven.test.skip=true install

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /workspace/backend/notification-service/target/notification-service-*.jar app.jar
EXPOSE 8080
ENV JAVA_OPTS=""
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar app.jar"]
