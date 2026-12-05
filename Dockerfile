# Imagen de Cuotify, en dos etapas:
#   1. "compilacion": un JDK compila y arma el jar.
#   2. la imagen final: solo un JRE y el jar. Sin Maven, sin código fuente ni
#      compilador: más chica y con menos cosas que puedan tener vulnerabilidades.

FROM eclipse-temurin:21-jdk-alpine AS compilacion
WORKDIR /fuente

# Primero solo lo necesario para bajar las dependencias. Docker guarda cada paso
# en caché: mientras el pom no cambie, no las vuelve a descargar en cada build.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN ./mvnw -B -q dependency:go-offline

COPY src src
# Los tests corren en el CI (y algunos necesitan Docker, que acá adentro no hay).
RUN ./mvnw -B -q package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Un usuario sin privilegios: si alguien llegara a explotar una falla de la app,
# no sería root dentro del contenedor.
RUN addgroup -S cuotify && adduser -S cuotify -G cuotify
USER cuotify

COPY --from=compilacion /fuente/target/cuotify-*.jar cuotify.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "cuotify.jar"]
