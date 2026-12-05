# ---- build ----------------------------------------------------------------------------------------
FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -DskipTests package

# ---- run ------------------------------------------------------------------------------------------
# A JDK, not a JRE: the code formatter (google-java-format) uses the compiler's own classes.
FROM eclipse-temurin:21-jdk-alpine

# The docker command-line client: the backend starts one sandbox container per run through it.
RUN apk add --no-cache docker-cli \
 && addgroup -S -g 10002 javajr \
 && adduser -S -u 10002 -G javajr -h /app javajr

WORKDIR /app
COPY --from=build /build/target/java-jr-backend-*.jar /app/app.jar

USER javajr
ENV DOCKER_CONFIG=/tmp/.docker \
    JDK_JAVA_OPTIONS="-XX:MaxRAMPercentage=60"
EXPOSE 8080

# The --add-exports options are required by google-java-format on Java 17 and later (same list as pom.xml).
ENTRYPOINT ["java", \
  "--add-exports=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED", \
  "--add-exports=jdk.compiler/com.sun.tools.javac.code=ALL-UNNAMED", \
  "--add-exports=jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED", \
  "--add-exports=jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED", \
  "--add-exports=jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED", \
  "--add-exports=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED", \
  "-jar", "/app/app.jar"]