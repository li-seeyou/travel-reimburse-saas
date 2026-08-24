# syntax=docker/dockerfile:1
# 参数化多阶段构建：docker build --build-arg MODULE=gateway-service .
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
ARG MODULE=gateway-service
ENV MAVEN_OPTS=-Xmx768m
COPY settings.xml /usr/share/maven/conf/settings.xml
COPY pom.xml ./
COPY common/pom.xml common/
COPY gateway-service/pom.xml gateway-service/
COPY tenant-user-service/pom.xml tenant-user-service/
COPY expense-core-service/pom.xml expense-core-service/
COPY audit-flow-service/pom.xml audit-flow-service/
COPY finance-settle-service/pom.xml finance-settle-service/
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline -pl ${MODULE} -am || true
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -pl ${MODULE} -am -DskipTests

FROM eclipse-temurin:17-jre
ARG MODULE=gateway-service
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms128m -Xmx192m -XX:MaxMetaspaceSize=160m -XX:MaxDirectMemorySize=64m -XX:+UseG1GC"
WORKDIR /app
COPY --from=build /build/${MODULE}/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -Djava.security.egd=file:/dev/./urandom -jar app.jar"]
