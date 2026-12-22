# The whole application in one image: the API also serves the web client.

FROM node:24-slim AS web
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
# Public by design: they show the demo account on the sign-in page. Leave them empty to hide it.
ARG VITE_DEMO_EMAIL=
ARG VITE_DEMO_PASSWORD=
RUN npm run build

FROM eclipse-temurin:21-jdk AS api
WORKDIR /app
COPY backend/.mvn .mvn
COPY backend/mvnw backend/pom.xml ./
# Dependencies in their own layer, so changing code does not download them again.
RUN sh mvnw -B -q dependency:go-offline
COPY backend/src/main src/main
COPY --from=web /app/frontend/dist src/main/resources/static
RUN sh mvnw -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/stockflow-api-*.jar extract --destination extracted \
    && mv extracted/stockflow-api-*.jar extracted/app.jar

FROM eclipse-temurin:21-jre
RUN useradd --system stockflow
WORKDIR /app
COPY --from=api /app/extracted/lib lib
COPY --from=api /app/extracted/app.jar .
USER stockflow
# Sized for a 512 MB server: half for the heap, the rest for the JVM itself.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
