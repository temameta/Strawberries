# syntax=docker/dockerfile:1
FROM gradle:8.14-jdk21 AS builder
ENV GRADLE_USER_HOME=/gradle-cache
WORKDIR /build
COPY settings.gradle .
COPY build.gradle .
COPY api/user-api api/user-api
COPY service/user-service service/user-service
RUN --mount=type=cache,id=strawberries-gradle,target=/gradle-cache gradle :service:user-service:build -x test --no-daemon && rm -f service/user-service/build/libs/*-plain.jar

FROM eclipse-temurin:21-jdk-alpine AS extractor
WORKDIR /layers
COPY --from=builder /build/service/user-service/build/libs/*.jar app.jar
RUN java -Djarmode=layertools -jar app.jar extract

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S spring && adduser -S spring -G spring
USER spring
COPY --from=extractor /layers/dependencies/ ./
COPY --from=extractor /layers/spring-boot-loader/ ./
COPY --from=extractor /layers/snapshot-dependencies/ ./
COPY --from=extractor /layers/application/ ./
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
