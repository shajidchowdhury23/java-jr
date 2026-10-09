ARG JAVA_VERSION=21
FROM eclipse-temurin:${JAVA_VERSION}-jdk-alpine

# Unprivileged user: user code never runs as root.
RUN addgroup -S -g 10001 sandbox \
 && adduser -S -u 10001 -G sandbox -h /home/sandbox -s /sbin/nologin sandbox

USER sandbox
WORKDIR /workspace