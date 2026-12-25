import net.ltgt.gradle.errorprone.CheckSeverity
import net.ltgt.gradle.errorprone.errorprone
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    java
    jacoco
    id("org.springframework.boot") version "4.2.1"
    id("net.ltgt.errorprone") version "5.2.0"
    id("com.diffplug.spotless") version "8.12.0"
    id("info.solidsoft.pitest") version "1.19.0"
}

group = "app.clanstats"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

// Every resolved dependency, transitive ones included, is pinned in gradle.lockfile, which
// Dependabot updates with the build file. After changing dependencies, run
// ./gradlew resolveAndLockAll --write-locks and commit the lockfile.
dependencyLocking {
    lockAllConfigurations()
}

tasks.register("resolveAndLockAll") {
    notCompatibleWithConfigurationCache("Resolves all configurations to write the lockfile")
    doFirst {
        require(gradle.startParameter.isWriteDependencyLocks) { "Run with --write-locks" }
    }
    doLast {
        configurations.filter { it.isCanBeResolved }.forEach { it.resolve() }
    }
}

repositories {
    mavenCentral()
}

val bootBom = SpringBootPlugin.BOM_COORDINATES
val modulithBom = "org.springframework.modulith:spring-modulith-bom:2.2.0"
val postgresImage = "postgres:19-alpine"

// jOOQ code generation (src/jooqCodegen): applies the Flyway migrations to a throwaway PostgreSQL
// container and generates classes into the build directory. Generated sources are not committed.
val jooqCodegen: SourceSet by sourceSets.creating
val generatedJooqDir = layout.buildDirectory.dir("generated/jooq")
val migrationsDir = layout.projectDirectory.dir("src/main/resources/db/migration")

val generateJooq by tasks.registering(JavaExec::class) {
    group = "build"
    description = "Generates jOOQ classes from the Flyway migrations (requires Docker)."
    classpath = jooqCodegen.runtimeClasspath
    mainClass = "app.clanstats.codegen.JooqCodegen"
    systemProperty("org.slf4j.simpleLogger.defaultLogLevel", "warn")
    inputs.dir(migrationsDir).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.property("postgresImage", postgresImage)
    outputs.dir(generatedJooqDir)
    outputs.cacheIf { true }
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            migrationsDir.asFile.absolutePath,
            generatedJooqDir.get().asFile.absolutePath,
            "app.clanstats.jooq",
            postgresImage,
        )
    })
}

sourceSets.main {
    java.srcDir(generateJooq)
}

dependencies {
    implementation(platform(bootBom))
    implementation(platform(modulithBom))
    developmentOnly(platform(bootBom))

    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-jooq")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.jspecify:jspecify:1.0.1")
    implementation("org.springframework.modulith:spring-modulith-starter-core")
    implementation("org.springframework.modulith:spring-modulith-starter-jdbc")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-api:3.3.0")
    runtimeOnly("org.postgresql:postgresql")
    runtimeOnly("io.micrometer:micrometer-registry-prometheus")

    developmentOnly("org.springframework.boot:spring-boot-docker-compose")

    "jooqCodegenImplementation"(platform(bootBom))
    "jooqCodegenImplementation"("org.jooq:jooq-codegen")
    "jooqCodegenImplementation"("org.flywaydb:flyway-core")
    "jooqCodegenImplementation"("org.testcontainers:testcontainers-postgresql")
    "jooqCodegenRuntimeOnly"("org.flywaydb:flyway-database-postgresql")
    "jooqCodegenRuntimeOnly"("org.postgresql:postgresql")
    "jooqCodegenRuntimeOnly"("org.slf4j:slf4j-simple")

    errorprone("com.google.errorprone:error_prone_core:2.54.0")
    errorprone("com.uber.nullaway:nullaway:0.14.4")
}

// Unit tests (src/test): fast, isolated, no Spring context, no database, no network.
// Integration tests (src/integrationTest): Spring context with PostgreSQL via Testcontainers.
// Test helpers (src/fixtures/java) and synthetic API responses (src/fixtures/resources) are
// shared by both suites.
testing {
    suites {
        named<JvmTestSuite>("test") {
            useJUnitJupiter()
            sources {
                java.srcDir("src/fixtures/java")
                resources.srcDir("src/fixtures/resources")
            }
            dependencies {
                implementation(platform(bootBom))
                implementation(platform(modulithBom))
                implementation("org.assertj:assertj-core")
                implementation("org.springframework.modulith:spring-modulith-core")
                implementation("org.mockito:mockito-junit-jupiter")
                implementation("com.tngtech.archunit:archunit-junit5:1.5.1")
            }
            targets.all {
                testTask.configure {
                    // Unit tests must stay fast; slow ones are reported in the build output.
                    addTestListener(SlowTestReporter(thresholdMillis = 500))
                }
            }
        }

        register<JvmTestSuite>("integrationTest") {
            useJUnitJupiter()
            sources {
                java.srcDir("src/fixtures/java")
                resources.srcDir("src/fixtures/resources")
            }
            dependencies {
                implementation(project())
                implementation(platform(bootBom))
                implementation("org.springframework.boot:spring-boot-starter-webmvc-test")
                implementation("org.springframework.boot:spring-boot-starter-flyway-test")
                implementation("org.springframework.boot:spring-boot-starter-jooq-test")
                implementation("org.springframework.boot:spring-boot-testcontainers")
                implementation("org.testcontainers:testcontainers-junit-jupiter")
                implementation("org.testcontainers:testcontainers-postgresql")
                implementation(platform(modulithBom))
                implementation("org.flywaydb:flyway-core")
                implementation("org.springframework:spring-jdbc")
                implementation("org.springframework.modulith:spring-modulith-api")
                implementation("org.springframework.modulith:spring-modulith-events-api")
                implementation("io.micrometer:micrometer-core")
            }
            targets.all {
                testTask.configure {
                    shouldRunAfter(tasks.named("test"))
                    // UPDATE_OPENAPI=true rewrites the committed contract instead of comparing with it.
                    environment("UPDATE_OPENAPI", providers.environmentVariable("UPDATE_OPENAPI").getOrElse("false"))
                    inputs.files(layout.projectDirectory.file("../api/openapi.json")).withPropertyName("openApiContract")
                }
            }
        }
    }
}

tasks.named("check") {
    dependsOn(testing.suites.named("integrationTest"))
}

tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-processing", "-Werror", "-parameters"))
    options.errorprone {
        disableWarningsInGeneratedCode = true
        excludedPaths = ".*/build/generated/.*"
        check("NullAway", CheckSeverity.ERROR)
        option("NullAway:AnnotatedPackages", "app.clanstats")
        option("NullAway:JSpecifyMode", "true")
    }
}

// Coverage of the unit and integration tests, without the generated jOOQ classes.
val coveredClasses = sourceSets.main.get().output.asFileTree.matching {
    exclude("app/clanstats/jooq/**", "app/clanstats/ClanStatsApplication.class")
}

// Minimum coverage; CI fails below it. Raised when coverage rises, never lowered
// (docs/development.md, "Test coverage").
tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test, tasks.named("integrationTest"))
    executionData.setFrom(fileTree(layout.buildDirectory).include("jacoco/*.exec"))
    classDirectories.setFrom(coveredClasses)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.96".toBigDecimal()
            }
            limit {
                counter = "BRANCH"
                minimum = "0.91".toBigDecimal()
            }
        }
    }
}

tasks.jacocoTestReport {
    dependsOn(tasks.test, tasks.named("integrationTest"))
    executionData.setFrom(fileTree(layout.buildDirectory).include("jacoco/*.exec"))
    classDirectories.setFrom(coveredClasses)
    reports {
        xml.required = true
        html.required = true
    }
}

// Libraries of the main code for the SonarQube Cloud analysis (job `sonarqube` in .github/workflows/ci.yml):
// rules that need types resolve them from these jars.
tasks.register<Sync>("sonarLibraries") {
    from(configurations.compileClasspath)
    into(layout.buildDirectory.dir("sonar-libraries"))
}

// Mutation testing: checks that unit tests detect injected faults, not just execute code.
pitest {
    pitestVersion = "1.30.2"
    junit5PluginVersion = "1.2.3"
    targetClasses = setOf("app.clanstats.*")
    excludedClasses = setOf("app.clanstats.ClanStatsApplication", "app.clanstats.jooq.*")
    threads = Runtime.getRuntime().availableProcessors()
    outputFormats = setOf("HTML", "XML")
    timestampedReports = false
    failWhenNoMutations = false
    // Reported only for now; a threshold is introduced once domain code exists.
    mutationThreshold = 0
}

spotless {
    java {
        target("src/**/*.java")
        palantirJavaFormat("2.103.0")
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
    kotlinGradle {
        target("*.gradle.kts")
        trimTrailingWhitespace()
        endWithNewline()
    }
}

class SlowTestReporter(private val thresholdMillis: Long) : TestListener {
    override fun beforeSuite(suite: TestDescriptor) {}
    override fun afterSuite(suite: TestDescriptor, result: TestResult) {}
    override fun beforeTest(testDescriptor: TestDescriptor) {}
    override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {
        val duration = result.endTime - result.startTime
        if (duration > thresholdMillis) {
            println("SLOW UNIT TEST (${duration} ms > ${thresholdMillis} ms): ${testDescriptor.className}.${testDescriptor.name}")
        }
    }
}
