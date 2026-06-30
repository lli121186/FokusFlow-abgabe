FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
# Copy full backend context so the parent POM and modules are available
COPY . .
WORKDIR /workspace/backend
# Build only the planner module and its required modules
RUN mvn -B -pl planner-service -am -Dmaven.test.skip=true install

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /workspace/backend/planner-service/target/planner-service-*.jar app.jar
EXPOSE 8080
ENV JAVA_OPTS=""
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar app.jar"]
