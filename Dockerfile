FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw
RUN --mount=type=cache,target=/root/.m2 sh mvnw -B -ntp -DskipTests compile
COPY src src
RUN --mount=type=cache,target=/root/.m2 sh mvnw -B -ntp clean package
FROM eclipse-temurin:21-jdk
COPY --from=build /build/target/*.jar /app.jar
USER 10001
ENTRYPOINT ["java","-jar","/app.jar"]
