FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
# Copy full backend context so the parent POM and modules are available
COPY . .
WORKDIR /workspace/backend
# Build/install reactor artifacts required by preferences-service into local repo
# Retry wrapper: zentrale Maven-Server können gelegentlich 500/5xx zurückgeben.
# Versuche bis zu 5x mit kurzen Pausen, damit ein transienter Fehler den Build
# nicht sofort abbrechen lässt.
RUN set -eux; \
	max_retries=5; \
	attempt=1; \
	echo "Building preferences-service..."; \
	until mvn -B -pl preferences-service -am -Dmaven.test.skip=true install; do \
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
COPY --from=build /workspace/backend/preferences-service/target/preferences-service-*.jar app.jar
EXPOSE 8080
ENV JAVA_OPTS=""
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar app.jar"]
