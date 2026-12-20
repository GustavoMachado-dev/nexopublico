# Production image of the backend. Tests do not run here (they need the embedded Postgres); CI runs them first
# with ./mvnw verify.

FROM eclipse-temurin:21.0.13.1_2-jdk-noble AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
# The Maven cache stays outside the image and is reused between builds.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -q -B -DskipTests package \
    && java -Djarmode=tools -jar target/nexopublico-*.jar extract --layers --launcher --destination extraido

FROM eclipse-temurin:21.0.13.1_2-jre-noble
RUN useradd --system --uid 10001 --home-dir /app nexo \
    && mkdir -p /dados/bruto /dados/exportacao && chown nexo /dados/bruto /dados/exportacao
WORKDIR /app
# One layer per group, from the one that changes least (dependencies) to the one that changes most (code): a rebuild
# only replaces the last one.
COPY --from=build /build/extraido/dependencies/ ./
COPY --from=build /build/extraido/spring-boot-loader/ ./
COPY --from=build /build/extraido/snapshot-dependencies/ ./
COPY --from=build /build/extraido/application/ ./
USER nexo
# Heap at 60% of the container's mem_limit: the rest is left for metaspace, threads, direct buffers (up to 128 MB) and
# compiled code. Out of memory, the process exits and Docker restarts it instead of running on with errors.
ENV NEXO_DIRETORIO_BRUTO=/dados/bruto \
    NEXO_DIRETORIO_EXPORTACAO=/dados/exportacao \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:MaxDirectMemorySize=128m -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
