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
    implementation(libs.springdoc.openapi.webmvc.api)
    implementation(libs.jsoup)
    runtimeOnly(libs.flyway.database.postgresql)
    runtimeOnly(libs.postgresql)
    // Starts the PostgreSQL of compose.yaml for `./gradlew bootRun`; never packaged in the jar.
    developmentOnly(libs.spring.boot.docker.compose)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.boot.starter.data.jpa.test)
    testImplementation(libs.spring.boot.starter.security.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.archunit)
    testImplementation(libs.wiremock.standalone)
    testImplementation(libs.awaitility)
    // In-memory LDAP directory for the LDAP avatar tests; never on the runtime classpath (rem-home uses JNDI).
    testImplementation(libs.unboundid.ldapsdk)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Only the executable Spring Boot jar is produced (no "-plain" jar).
tasks.jar {
    enabled = false
}

// ---------------------------------------------------------------------------------------------
// Frontend (frontend/, pnpm): checked by `check` and packaged into the jar as static resources.
// pnpm (and Node) must be on the PATH. With -PskipFrontend the frontend tasks are disabled and the
// already built frontend/dist is packaged as is (used by the Docker build, which builds the SPA in
// its own stage); in that case neither pnpm nor frontend sources are needed.
// ---------------------------------------------------------------------------------------------
val skipFrontend = providers.gradleProperty("skipFrontend").isPresent
val frontendDir = layout.projectDirectory.dir("frontend")
val frontendDist = frontendDir.dir("dist")
val openApiContract = layout.projectDirectory.file("openapi/rem-home.json")
val pnpm = if (System.getProperty("os.name").startsWith("Windows")) "pnpm.cmd" else "pnpm"

/** Everything the frontend checks and build read: sources, configuration and the API contract. */
fun frontendSources() = files(
    fileTree(frontendDir) {
        exclude("node_modules/", "dist/", "coverage/", "src/api/schema.gen.ts", "**/*.tsbuildinfo")
    },
    openApiContract,
)

val pnpmInstall = tasks.register<Exec>("pnpmInstall") {
    group = "frontend"
    description = "Installs the frontend dependencies from the lockfile."
    enabled = !skipFrontend
    workingDir = frontendDir.asFile
    commandLine(pnpm, "install", "--frozen-lockfile")
    inputs.files(
        frontendDir.file("package.json"),
        frontendDir.file("pnpm-lock.yaml"),
        frontendDir.file("pnpm-workspace.yaml"),
    ).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("manifests")
    outputs.file(frontendDir.file("node_modules/.modules.yaml")).withPropertyName("installState")
}

val frontendCheck = tasks.register<Exec>("frontendCheck") {
    group = "verification"
    description = "Runs the frontend formatting, lint, type checks and tests."
    enabled = !skipFrontend
    dependsOn(pnpmInstall)
    workingDir = frontendDir.asFile
    commandLine(pnpm, "run", "ci:check")
    inputs.files(frontendSources()).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("sources")
    val successMarker = layout.buildDirectory.file("frontend-check/success")
    outputs.file(successMarker).withPropertyName("successMarker")
    outputs.cacheIf { true }
    doLast { successMarker.get().asFile.writeText("frontend checks passed\n") }
}

val frontendBuild = tasks.register<Exec>("frontendBuild") {
    group = "build"
    description = "Builds the production SPA into frontend/dist."
    enabled = !skipFrontend
    dependsOn(pnpmInstall)
    // Both run `gen:api` and `tsc -b` in the same directory: never at the same time.
    mustRunAfter(frontendCheck)
    workingDir = frontendDir.asFile
    commandLine(pnpm, "run", "build")
    inputs.files(frontendSources()).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("sources")
    outputs.dir(frontendDist).withPropertyName("dist")
    outputs.cacheIf { true }
}

tasks.processResources {
    if (skipFrontend) {
        from(frontendDist) { into("static") }
    } else {
        from(frontendBuild) { into("static") }
    }
}

tasks.check {
    dependsOn(frontendCheck)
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

    // OpenApiContractIT compares the generated API description with the versioned contract;
    // `./gradlew test -PupdateOpenApi` rewrites the contract instead.
    val updateOpenApi = providers.gradleProperty("updateOpenApi").isPresent
    inputs.files(openApiContract).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("openApiContract")
    inputs.property("updateOpenApi", updateOpenApi)
    systemProperty("openapi.contract", openApiContract.asFile.absolutePath)
    systemProperty("openapi.update", updateOpenApi.toString())
    if (updateOpenApi) {
        outputs.upToDateWhen { false }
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
