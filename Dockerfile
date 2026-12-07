FROM maven:3.9.11-eclipse-temurin-21-alpine AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN export JAVA_TOOL_OPTIONS="-Xmx448m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC"; mvn -B verify \
 && jlink -J-Xmx448m -J-XX:ActiveProcessorCount=2 --add-modules java.base,java.logging,java.sql,java.management,jdk.management,jdk.unsupported,java.naming,java.desktop,java.security.jgss,java.instrument,java.net.http,jdk.crypto.ec,java.xml \
    --strip-debug --no-man-pages --no-header-files --compress=zip-6 --output /runtime

FROM alpine:3.22.2
RUN apk add --no-cache libstdc++ && addgroup -S -g 10001 app && adduser -S -D -u 10001 -G app app
WORKDIR /app
COPY --from=build /runtime /opt/java
COPY --from=build /build/target/sentiment-api-1.0.0.jar /app/sentiment-api.jar
ENV PORT=8080
EXPOSE 8080
USER 10001:10001
ENTRYPOINT ["/opt/java/bin/java", "-XX:MaxRAMPercentage=65", "-Djava.awt.headless=true", "-jar", "/app/sentiment-api.jar"]
