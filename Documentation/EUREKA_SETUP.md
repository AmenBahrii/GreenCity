# Eureka Server & Microservice Registration Setup

This document summarizes the changes made to configure the **Eureka Discovery Server** and register the GreenCity microservices with it.

## 1. Eureka Server (`Backend/eureka-server`)

- **Maven Configuration (`Backend/eureka-server/pom.xml`)**:
  - Updated Spring Boot parent to `4.2.0` and Spring Cloud to `2026.0.0`.
  - Configured Java version to `17`.
  - Set artifact coordinates to `com.example:eureka:0.0.1-SNAPSHOT`.
  - Added `spring-cloud-starter-netflix-eureka-server` and `spring-boot-starter-test` dependencies.
  - Added Maven Wrapper (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`).
- **Application Entry Point (`Backend/eureka-server/src/main/java/com/example/eureka/EurekaApplication.java`)**:
  - Configured the main Spring Boot application class with `@EnableEurekaServer`.
- **Server Properties (`Backend/eureka-server/src/main/resources/application.properties`)**:
  - `spring.application.name=eureka`
  - `server.port=8761`
  - `eureka.client.register-with-eureka=false`
  - `eureka.client.fetch-registry=false`
- **Tests**:
  - Added `Backend/eureka-server/src/test/java/com/example/eureka/EurekaApplicationTests.java`.

## 2. Java 17 Alignment Across Services

Updated `<java.version>` to `17` in the `pom.xml` files of:
- `Backend/api-gateway/pom.xml`
- `Backend/config-server/pom.xml`
- `Backend/microservices/ms1-citizen-complaint/pom.xml`
- `Backend/microservices/ms2-human-resources/pom.xml`
- `Backend/microservices/ms3-field-operations/pom.xml`
- `Backend/microservices/ms4-municipal-resources/pom.xml`

## 3. Microservice Registration with Eureka

Enabled Eureka client registration in `src/main/resources/application.properties` for all four microservices:
- `ms1-citizen-complaint`
- `ms2-human-resources`
- `ms3-field-operations`
- `ms4-municipal-resources`

Each service's `application.properties` was updated with:
```properties
eureka.client.enabled=${EUREKA_ENABLED:true}

#eureka
eureka.client.service-url.defaultZone=http://localhost:8761/eureka/
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
```
