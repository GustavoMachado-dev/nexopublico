# Imagem de produção do backend. Os testes não rodam aqui (precisam do Postgres embutido); rodam antes, com ./mvnw test.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
# O cache do Maven fica fora da imagem e é reaproveitado entre builds.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -q -B -DskipTests package \
    && java -Djarmode=tools -jar target/nexopublico-*.jar extract --layers --launcher --destination extraido

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --home-dir /app nexo \
    && mkdir -p /dados/bruto /dados/exportacao && chown nexo /dados/bruto /dados/exportacao
WORKDIR /app
# Uma camada por grupo, da que menos muda (dependências) para a que mais muda (código): rebuilds só trocam a última.
COPY --from=build /build/extraido/dependencies/ ./
COPY --from=build /build/extraido/spring-boot-loader/ ./
COPY --from=build /build/extraido/snapshot-dependencies/ ./
COPY --from=build /build/extraido/application/ ./
USER nexo
ENV NEXO_DIRETORIO_BRUTO=/dados/bruto \
    NEXO_DIRETORIO_EXPORTACAO=/dados/exportacao \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
