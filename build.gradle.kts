plugins {
    java
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
    alias(libs.plugins.spotless)
}

group = "io.github.katarem"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(libs.versions.java.get())
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.flyway)
    implementation(libs.spring.boot.starter.security)
    implementation(libs.spring.boot.starter.security.oauth2.client)
    implementation(libs.spring.boot.starter.actuator)
    runtimeOnly(libs.flyway.database.postgresql)
    runtimeOnly(libs.postgresql)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.boot.starter.security.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.archunit)
    testImplementation(libs.wiremock.standalone)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Only the executable Spring Boot jar is produced (no "-plain" jar).
tasks.jar {
    enabled = false
}

tasks.test {
    useJUnitPlatform()

    // Integration tests use PostgreSQL from Testcontainers by default (CI).
    // Without a Docker daemon, point them to an existing database instead:
    //   export REM_HOME_TEST_DB_URL=jdbc:postgresql://localhost:5432/remhome_test
    //   export REM_HOME_TEST_DB_USERNAME=remhome REM_HOME_TEST_DB_PASSWORD=remhome
    // which activates the "localdb" test profile (src/test/resources/application-localdb.yml).
    val testDbUrl = providers.environmentVariable("REM_HOME_TEST_DB_URL")
    inputs.property("testDbUrl", testDbUrl.orElse(""))
    if (testDbUrl.isPresent) {
        systemProperty("spring.profiles.include", "localdb")
    }
}

spotless {
    java {
        palantirJavaFormat(libs.versions.palantir.java.format.get())
        formatAnnotations()
        toggleOffOn()
    }
    kotlinGradle {
        target("*.gradle.kts")
        trimTrailingWhitespace()
        leadingTabsToSpaces(4)
        endWithNewline()
    }
}
