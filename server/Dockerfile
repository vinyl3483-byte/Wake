FROM gradle:9.3.1-jdk21 AS build
WORKDIR /workspace
COPY gradlew ./gradlew
COPY gradle ./gradle
COPY server ./server
RUN chmod +x ./gradlew
WORKDIR /workspace/server
RUN ../gradlew --no-daemon installDist

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/server/build/install/telefam-server/ ./
ENV PORT=8080
EXPOSE 8080
CMD ["/app/bin/telefam-server"]
