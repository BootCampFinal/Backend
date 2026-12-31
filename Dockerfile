FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
# 코드만 바뀌면 받아 둔 라이브러리를 다시 쓴다
RUN ./gradlew dependencies --configuration runtimeClasspath --no-daemon -q > /dev/null
COPY src src
# 테스트는 CI가 한다
RUN ./gradlew bootJar --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home app
COPY --from=build /app/build/libs/*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
