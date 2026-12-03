FROM maven:3.9.7-amazoncorretto-21-al2023 AS build
WORKDIR /app
RUN --mount=type=bind,source=pom.xml,target=pom.xml,readonly \
    --mount=type=bind,source=src,target=src,readonly \
    --mount=type=bind,source=config,target=config,readonly \
    --mount=type=cache,target=/root/.m2 \
    mvn -B dependency:go-offline && \
    mvn -B clean verify && \
    cp "$(ls target/*.jar | grep -v javadoc | head -1)" /app/app.jar

FROM eclipse-temurin:21-jre-noble
RUN apt-get update && apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-spa tesseract-ocr-eng libtesseract-dev curl tzdata     && rm -rf /var/lib/apt/lists/*
ENV TZ=America/Mexico_City
ENV TESSDATA_PREFIX=/usr/share/tesseract-ocr/5/tessdata
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone
RUN groupadd --system app && useradd --system --gid app --no-create-home --shell /usr/sbin/nologin app
COPY --from=build --chown=app:app /app/app.jar /workspace/app.jar
COPY --chmod=0755 ./run.sh /run.sh
USER app
EXPOSE 9097
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD curl -fsS http://localhost:9097/api/management/health || exit 1
ENTRYPOINT ["/run.sh"]
