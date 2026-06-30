FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
# Copy full backend context so the parent POM and modules are available
COPY . .
WORKDIR /workspace/backend
# Build only the reflection module and its required modules
RUN set -eux; \
	max_retries=5; \
	attempt=1; \
	echo "Building reflection-service..."; \
	until mvn -B -pl reflection-service -am -Dmaven.test.skip=true install; do \
		if [ "$attempt" -ge "$max_retries" ]; then \
			echo "Maven build failed after $attempt attempts"; \
			exit 1; \
		fi; \
		echo "Maven build failed (attempt $attempt/$max_retries). Retrying in $((attempt * 5))s..."; \
		sleep $((attempt * 5)); \
		attempt=$((attempt + 1)); \
	done

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /workspace/backend/reflection-service/target/reflection-service-*.jar app.jar
EXPOSE 8080
ENV JAVA_OPTS=""
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar app.jar"]
