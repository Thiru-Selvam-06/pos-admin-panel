plugins {
    kotlin("jvm") version "2.0.21"
}

// The verification kit is pure Kotlin/JVM (no Android SDK dependencies) so that
// TicketVerifier / ClockDefense / StateEnforcer / TicketStorage can be unit tested
// on the host JVM. The consuming Android app embeds these sources; the JVM tests
// double as the contract conformance suite against contract/vectors/ticket.json.
repositories {
    mavenCentral()
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = false
    }
}
