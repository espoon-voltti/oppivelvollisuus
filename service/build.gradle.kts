// SPDX-FileCopyrightText: 2023-2024 City of Espoo
//
// SPDX-License-Identifier: LGPL-2.1-or-later

import com.ncorti.ktfmt.gradle.tasks.KtfmtFormatTask
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.springframework.boot.gradle.tasks.bundling.BootJar

plugins {
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.spring") version "2.5.0"
    id("org.flywaydb.flyway") version "13.15.0"
    id("com.ncorti.ktfmt.gradle") version "0.29.0"
    id("org.jlleitschuh.gradle.ktlint") version "14.2.0"
    id("org.owasp.dependencycheck") version "13.1.0"

    idea
}

java { sourceCompatibility = JavaVersion.VERSION_25 }

// CVE-2026-65637, CVE-2026-65182, CVE-2026-65183, CVE-2026-65905, CVE-2026-65927,
// CVE-2026-68763, CVE-2026-73180, CVE-2026-68525, CVE-2026-68569, CVE-2026-66422,
// CVE-2026-66299; overrides Spring Boot 4.1.1's tomcat 11.0.24
extra["tomcat.version"] = "11.0.25"

// Spring Boot 4.1.1 manages OpenTelemetry at 1.62.0. Set the property rather than importing the
// BOM: an `api(platform(...))` declaration is silently overridden by Spring Boot's dependency
// management, so it looks like a pin but isn't one.
extra["opentelemetry.version"] = "1.65.0"

repositories { mavenCentral() }

sourceSets {
    register("e2eTest") {
        compileClasspath += main.get().output + test.get().output
        runtimeClasspath += main.get().output + test.get().output
    }
}

val e2eTestImplementation: Configuration by configurations.getting {
    extendsFrom(configurations.testImplementation.get())
}

configurations["e2eTestRuntimeOnly"].extendsFrom(configurations.testRuntimeOnly.get())

idea { module { testSources = testSources + sourceSets["e2eTest"].kotlin.sourceDirectories } }

ktfmt { kotlinLangStyle() }

ktlint { version.set("1.8.0") }

// ktfmt 0.64 builds against kotlin-compiler-embeddable 2.3.20 and ktlint 1.8.0 against 2.2.21.
// The Kotlin plugin aligns both to the project's version, and the intellij-core they bundle cannot
// initialise against 2.4.20: "Extensions storage is not registered". Only the formatter
// classpaths are pinned, so the compiler used to build the service stays on 2.4.20.
// Remove once ktfmt-gradle and ktlint ship releases supporting it.
configurations
    .matching { it.name == "ktfmt" || it.name.startsWith("ktlint") }
    .configureEach {
        resolutionStrategy.eachDependency {
            if (
                requested.group == "org.jetbrains.kotlin" &&
                    requested.name == "kotlin-compiler-embeddable"
            ) {
                useVersion("2.4.10")
            }
        }
    }

dependencies {
    api(kotlin("stdlib"))
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    // cve fixes
    api("org.yaml:snakeyaml:2.7")

    // CVE-2025-11226
    api("ch.qos.logback:logback-classic:1.6.10")
    api("ch.qos.logback:logback-core:1.6.10")

    // CVE-2026-85532, CVE-2026-87830, CVE-2026-88920, CVE-2026-89238, CVE-2026-92121,
    // CVE-2026-92899, CVE-2026-95616
    implementation("org.apache.wss4j:wss4j-ws-security-common:4.0.3") { exclude("org.opensaml") }
    implementation("org.apache.wss4j:wss4j-ws-security-dom:4.0.3") { exclude("org.opensaml") }

    // Bouncy Castle 1.82 from wss4j: GHSA-574f-3g2m-x479, GHSA-9pwp-9qqc-pr26,
    // GHSA-p93r-85wp-75v3, GHSA-qp49-qgx5-5m26, GHSA-c3fc-8qff-9hwx
    implementation("org.bouncycastle:bcprov-jdk18on:1.87")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.87")
    implementation("org.bouncycastle:bcutil-jdk18on:1.87")

    api("org.springframework.boot:spring-boot-starter")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
    implementation("org.springframework.ws:spring-ws-security") { exclude("org.opensaml") }

    implementation("com.zaxxer:HikariCP:7.1.0")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.postgresql:postgresql:42.7.15")
    api(platform("org.jdbi:jdbi3-bom:3.55.0"))
    implementation("org.jdbi:jdbi3-core")
    implementation("org.jdbi:jdbi3-jackson3")
    implementation("org.jdbi:jdbi3-kotlin")
    implementation("org.jdbi:jdbi3-postgres")

    api(platform("tools.jackson:jackson-bom:3.3.1"))
    implementation("tools.jackson.core:jackson-core")
    implementation("tools.jackson.core:jackson-databind")
    implementation("tools.jackson.module:jackson-module-kotlin")

    implementation("com.squareup.okhttp3:okhttp:5.5.1")

    implementation("com.auth0:java-jwt:4.6.2")

    implementation("net.logstash.logback:logstash-logback-encoder:9.0")
    implementation("ch.qos.logback:logback-access:1.6.10")
    implementation("io.github.oshai:kotlin-logging-jvm:8.0.7")

    implementation("io.opentelemetry:opentelemetry-api")
    implementation("com.github.kagkarlsson:db-scheduler:17.3.0")
    implementation("org.unbescape:unbescape:1.1.8.RELEASE")

    testImplementation(kotlin("test"))
    testImplementation(kotlin("test-junit5"))
    api(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("io.kotest:kotest-property:6.2.7")
    testImplementation("com.microsoft.playwright:playwright:1.66.0")
}

tasks.withType<KotlinCompile> {
    compilerOptions {
        jvmTarget = JvmTarget.fromTarget("25")
        allWarningsAsErrors = true
        freeCompilerArgs =
            listOf(
                // Workaround for a bug that will be fixed in the next Kotlin release
                // https://youtrack.jetbrains.com/issue/KT-78352
                "-Xwarning-level=IDENTITY_SENSITIVE_OPERATIONS_WITH_VALUE_TYPE:disabled",

                // This will become the default in the future
                // https://kotlinlang.org/docs/whatsnew2020.html#data-class-copy-function-to-have-the-same-visibility-as-constructor
                "-Xconsistent-data-class-copy-visibility",
            )
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    outputs.upToDateWhen { false }
}

tasks.getByName<Jar>("jar") { archiveClassifier.set("") }

tasks.getByName<BootJar>("bootJar") { archiveClassifier.set("boot") }

tasks.register("resolveDependencies") {
    description = "Resolves all dependencies"
    doLast {
        configurations
            .matching {
                it.isCanBeResolved &&
                    // ignore configurations that fetch sources (e.g. Java source code)
                    !it.name.endsWith("dependencySources", ignoreCase = true)
            }
            .map {
                val files = it.resolve()
                it.name to files.size
            }
            .groupBy({ (_, count) -> count }) { (name, _) -> name }
            .forEach { (count, names) ->
                println(
                    "Resolved $count dependency files for configurations: ${names.joinToString(", ")}",
                )
            }
    }
}

tasks {
    test { systemProperty("spring.profiles.active", "test") }

    bootRun { systemProperty("spring.profiles.active", "local") }

    register<KtfmtFormatTask>("ktfmtPrecommit") {
        source = project.fileTree(rootDir)
        include("**/*.kt")
    }

    register("e2eTestDeps", JavaExec::class) {
        group = "build"
        classpath = sourceSets["e2eTest"].runtimeClasspath
        mainClass = "com.microsoft.playwright.CLI"
        args("install-deps")
    }

    register("e2eTest", Test::class) {
        useJUnitPlatform()
        group = "verification"
        testClassesDirs = sourceSets["e2eTest"].output.classesDirs
        classpath = sourceSets["e2eTest"].runtimeClasspath
        shouldRunAfter("test")
        outputs.upToDateWhen { false }
        systemProperty("spring.profiles.active", "e2e")
        testLogging {
            showStandardStreams = true
            events("passed", "skipped", "failed")
        }
    }

    dependencyCheck {
        failBuildOnCVSS = 0.0f
        // In CI, use only the prebuilt nightly NVD cache mounted by owasp-cache-get
        // and never fetch updates at analyze time. Locally keep autoUpdate on so a
        // dev run can populate/refresh its own database.
        autoUpdate = System.getenv("CI") != "true"
        analyzers.apply {
            assemblyEnabled = false
            nodeAudit.apply { enabled = false }
            nodePackage.apply { enabled = false }
            nuspecEnabled = false
            ossIndex.apply { enabled = false }
        }
        nvd.apply { apiKey = System.getenv("NVD_API_KEY") }
        suppressionFile = "$projectDir/owasp-suppressions.xml"
    }
}

flyway {
    url = "jdbc:postgresql://localhost:5432/oppivelvollisuus"
    user = "oppivelvollisuus"
    password = "postgres"
    cleanDisabled = false
}
