# Dockerfile en dos etapas:
#  1) se compila el proyecto con Maven
#  2) la imagen final solo lleva el JRE y el .jar (mas liviana)

# ---------- Etapa 1: compilacion ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Primero solo el pom para aprovechar la cache de dependencias
COPY pom.xml .
RUN mvn -q dependency:go-offline

COPY src ./src
# Las pruebas se corren en el pipeline de CI, aqui se omiten para construir mas rapido
RUN mvn -q package -DskipTests

# ---------- Etapa 2: imagen final ----------
FROM eclipse-temurin:21-jre

# Version de la app (el pipeline le pasa el SHA del commit)
ARG APP_VERSION=dev
ENV APP_VERSION=${APP_VERSION} \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"

LABEL org.opencontainers.image.source="https://github.com/3dwinC4astro/Actividad-3-Trabajo-K8S"

# Usuario sin privilegios
RUN useradd --uid 10001 --no-create-home appuser

WORKDIR /app
COPY --from=build /build/target/app.jar app.jar

USER 10001
EXPOSE 8080

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
