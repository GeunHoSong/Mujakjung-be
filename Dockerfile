# 1. Spring Boot 빌드 환경
FROM eclipse-temurin:21-jdk AS builder

WORKDIR /app

COPY . .

RUN chmod +x gradlew
RUN ./gradlew bootJar --no-daemon

# 2. Spring Boot 실행 환경
FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=builder /app/build/libs/*.jar app.jar

# 3. 서버 포트
EXPOSE 8080

# 4. 메모리 설정 및 서버 실행
ENTRYPOINT ["java", "-Xms128m", "-Xmx512m", "-jar", "app.jar"]