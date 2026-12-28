# Image commune aux 10 modules Java. Tous sont compilés une seule fois ; l'argument MODULE choisit celui de l'image.
FROM eclipse-temurin:21-jdk AS compilation
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp -q -T 2 -DskipTests package

FROM eclipse-temurin:21-jre-alpine
ARG MODULE
WORKDIR /app
RUN adduser -D -H gmao
COPY --from=compilation /src/${MODULE}/target/*.jar app.jar
USER gmao
# Une dizaine de services sur un même poste : mémoire limitée, démarrage rapide
ENV JAVA_TOOL_OPTIONS="-Xmx320m -XX:MaxMetaspaceSize=220m -XX:TieredStopAtLevel=1 -XX:+UseSerialGC"
ENTRYPOINT ["java", "-jar", "app.jar"]
