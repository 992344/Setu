# ---- build ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# ---- run ----
FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-eng \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /app/target/setu-backend.jar /app/app.jar
# Render's free plan has 512 MB of memory; keep the JVM small and OCR single-threaded.
# The whole container (JVM heap + metaspace + code cache + tesseract) must stay under 512 MB.
ENV JAVA_OPTS="-Xmx150m -Xss256k -XX:+UseSerialGC -XX:MaxMetaspaceSize=110m -XX:ReservedCodeCacheSize=32m -XX:MaxDirectMemorySize=16m -XX:TieredStopAtLevel=1 -XX:CICompilerCount=1 -XX:+ExitOnOutOfMemoryError" \
    OCR_THREADS=1 \
    OMP_THREAD_LIMIT=1 \
    MALLOC_ARENA_MAX=2
EXPOSE 8080
CMD ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
