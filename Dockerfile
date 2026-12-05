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
# El jar "extraído" (la app y sus librerías como archivos sueltos) es lo que
# permite usar CDS, más abajo.
RUN cp target/cuotify-*.jar cuotify.jar \
    && java -Djarmode=tools -jar cuotify.jar extract --destination extraido

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Un usuario sin privilegios: si alguien llegara a explotar una falla de la app,
# no sería root dentro del contenedor.
RUN addgroup -S cuotify && adduser -S cuotify -G cuotify

COPY --from=compilacion /fuente/extraido ./

# CDS (Class Data Sharing): la JVM carga y verifica miles de clases al arrancar.
# Acá se arranca la app una vez, al construir la imagen, y se guarda ese trabajo en
# cuotify.jsa; cada arranque real lo reutiliza. Medido con 0,1 CPU y 512 MB (el plan
# gratis de Render): de 217 s a 99 s hasta la primera respuesta, junto con
# TieredStopAtLevel=1 (un JIT más simple: arranca antes, optimiza menos el código
# que corre mucho; para esta API alcanza).
RUN java -XX:ArchiveClassesAtExit=cuotify.jsa -Dspring.context.exit=onRefresh -jar cuotify.jar

USER cuotify

EXPOSE 8080
ENTRYPOINT ["java", "-XX:SharedArchiveFile=cuotify.jsa", "-XX:TieredStopAtLevel=1", "-jar", "cuotify.jar"]
