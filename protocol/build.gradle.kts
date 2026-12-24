plugins {
    kotlin("jvm")
    id("com.google.protobuf") version "0.10.1"
    application
}

kotlin { jvmToolchain(17) }

dependencies {
    api("com.google.protobuf:protobuf-javalite:4.37.1")
    testImplementation(kotlin("test"))
}

protobuf {
    protoc { artifact = "com.google.protobuf:protoc:4.37.1" }
    generateProtoTasks {
        all().configureEach { builtins { named("java") { option("lite") } } }
    }
}

application { mainClass.set("musubi.protocol.CliKt") }

tasks.test { useJUnitPlatform() }
