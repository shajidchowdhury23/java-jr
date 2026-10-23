ARG JAVA_VERSION=21
FROM eclipse-temurin:${JAVA_VERSION}-jdk-alpine

# Unprivileged user: user code never runs as root.
RUN addgroup -S -g 10001 sandbox \
 && adduser -S -u 10001 -G sandbox -h /home/sandbox -s /sbin/nologin sandbox

# A class-data archive for javac: javac starts faster when its classes are already processed
# (measured on the development machine: about 28 percent faster compiles).
# It is created by compiling a sample program with the same JVM options the backend uses.
# If the archive is ever missing or stale, the JVM silently ignores it.
# Keep the -J options in sync with DockerCommands.javac.
COPY warmup/Warmup.java /tmp/warmup/Warmup.java
RUN javac -J-XX:ArchiveClassesAtExit=/opt/javac.jsa \
          -J-XX:+UseSerialGC -J-XX:TieredStopAtLevel=1 -J-Xmx256m \
          -proc:none -encoding UTF-8 -g -Xlint:all -d /tmp/warmup-out /tmp/warmup/Warmup.java \
 && chmod 444 /opt/javac.jsa \
 && rm -rf /tmp/warmup /tmp/warmup-out

USER sandbox
WORKDIR /workspace