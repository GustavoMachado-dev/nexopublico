# Imagem de produção do backend. Os testes não rodam aqui (precisam do Postgres embutido); rodam antes, com ./mvnw test.

FROM eclipse-temurin:21.0.13.1_2-jdk-noble AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
# O cache do Maven fica fora da imagem e é reaproveitado entre builds.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -q -B -DskipTests package \
    && java -Djarmode=tools -jar target/nexopublico-*.jar extract --layers --launcher --destination extraido

FROM eclipse-temurin:21.0.13.1_2-jre-noble
RUN useradd --system --uid 10001 --home-dir /app nexo \
    && mkdir -p /dados/bruto /dados/exportacao && chown nexo /dados/bruto /dados/exportacao
WORKDIR /app
# Uma camada por grupo, da que menos muda (dependências) para a que mais muda (código): rebuilds só trocam a última.
COPY --from=build /build/extraido/dependencies/ ./
COPY --from=build /build/extraido/spring-boot-loader/ ./
COPY --from=build /build/extraido/snapshot-dependencies/ ./
COPY --from=build /build/extraido/application/ ./
USER nexo
# Heap em 60% do mem_limit do contêiner: o resto fica para metaspace, threads, buffers diretos (até 128 MB) e código
# compilado. Sem memória, o processo sai e o Docker o reinicia, em vez de seguir com erros.
ENV NEXO_DIRETORIO_BRUTO=/dados/bruto \
    NEXO_DIRETORIO_EXPORTACAO=/dados/exportacao \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:MaxDirectMemorySize=128m -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
