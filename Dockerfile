FROM eclipse-temurin:21-jdk-noble AS build
WORKDIR /workspace
COPY gradle/wrapper/ gradle/wrapper/
COPY gradlew build.gradle settings.gradle ./
COPY src/main/ src/main/
# Windows checkouts can have CRLF and the wrapper need not be executable.
RUN sed -i 's/\r$//' gradlew \
    && bash ./gradlew --no-daemon --console=plain bootJar \
    && cp build/libs/*.jar /workspace/service.jar

FROM eclipse-temurin:21-jre-noble
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /workspace/service.jar ./service.jar
USER 10001:10001
EXPOSE 8082
# This read also exercises JDBC and the application tables.
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
    CMD ["curl", "--noproxy", "*", "-fsS", "--max-time", "4", "-o", "/dev/null", "http://127.0.0.1:8082/follow-ups"]
ENTRYPOINT ["java", "-jar", "/app/service.jar"]
