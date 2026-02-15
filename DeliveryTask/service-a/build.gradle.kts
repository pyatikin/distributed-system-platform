plugins {
    kotlin("jvm") version "1.9.22"
    id("com.github.johnrengelman.shadow") version "8.1.1"
    application
}

group = "com.delivery"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    implementation("io.ktor:ktor-server-core:2.3.7")
    implementation("io.ktor:ktor-server-netty:2.3.7")
    implementation("io.ktor:ktor-client-core:2.3.7")
    implementation("io.ktor:ktor-client-cio:2.3.7")
    implementation("io.opentelemetry:opentelemetry-api:1.34.1")
    implementation("ch.qos.logback:logback-classic:1.4.14")
}

application {
    mainClass.set("com.delivery.sender.ApplicationKt")
}

tasks.shadowJar {
    archiveClassifier.set("all")
    mergeServiceFiles()
}
