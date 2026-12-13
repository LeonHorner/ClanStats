import net.ltgt.gradle.errorprone.CheckSeverity
import net.ltgt.gradle.errorprone.errorprone
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    java
    jacoco
    id("org.springframework.boot") version "4.2.0"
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

repositories {
    mavenCentral()
}

val bootBom = SpringBootPlugin.BOM_COORDINATES
val modulithBom = "org.springframework.modulith:spring-modulith-bom:2.2.0"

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
    runtimeOnly("org.postgresql:postgresql")
    runtimeOnly("io.micrometer:micrometer-registry-prometheus")

    developmentOnly("org.springframework.boot:spring-boot-docker-compose")

    errorprone("com.google.errorprone:error_prone_core:2.53.0")
    errorprone("com.uber.nullaway:nullaway:0.14.4")
}

// Unit tests (src/test): fast, isolated, no Spring context, no database, no network.
// Integration tests (src/integrationTest): Spring context with PostgreSQL via Testcontainers.
testing {
    suites {
        named<JvmTestSuite>("test") {
            useJUnitJupiter()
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
            dependencies {
                implementation(project())
                implementation(platform(bootBom))
                implementation("org.springframework.boot:spring-boot-starter-webmvc-test")
                implementation("org.springframework.boot:spring-boot-starter-flyway-test")
                implementation("org.springframework.boot:spring-boot-testcontainers")
                implementation("org.testcontainers:testcontainers-junit-jupiter")
                implementation("org.testcontainers:testcontainers-postgresql")
                implementation(platform(modulithBom))
                implementation("org.flywaydb:flyway-core")
                implementation("org.springframework:spring-jdbc")
                implementation("org.springframework.modulith:spring-modulith-events-api")
                implementation("org.awaitility:awaitility")
            }
            targets.all {
                testTask.configure {
                    shouldRunAfter(tasks.named("test"))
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

tasks.jacocoTestReport {
    dependsOn(tasks.test, tasks.named("integrationTest"))
    executionData.setFrom(fileTree(layout.buildDirectory).include("jacoco/*.exec"))
    reports {
        xml.required = true
        html.required = true
    }
}

// Mutation testing: checks that unit tests detect injected faults, not just execute code.
pitest {
    pitestVersion = "1.30.2"
    junit5PluginVersion = "1.2.3"
    targetClasses = setOf("app.clanstats.*")
    excludedClasses = setOf("app.clanstats.ClanStatsApplication")
    threads = Runtime.getRuntime().availableProcessors()
    outputFormats = setOf("HTML", "XML")
    timestampedReports = false
    failWhenNoMutations = false
    // Reported only for now; a threshold is introduced once domain code exists.
    mutationThreshold = 0
}

spotless {
    java {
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
