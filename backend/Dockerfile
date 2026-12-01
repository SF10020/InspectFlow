# ---------- Etapa 1: compilación con Maven ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# ---------- Etapa 2: imagen de ejecución ----------
FROM eclipse-temurin:17-jre
RUN useradd --system --uid 1001 inspectflow
WORKDIR /app
COPY --from=build /src/target/inspectflow-api.jar app.jar
USER inspectflow
EXPOSE 8080
# Memoria acotada para VMs pequeñas (1-2 GB)
ENV JAVA_OPTS="-Xms128m -Xmx384m -XX:+UseSerialGC"
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
