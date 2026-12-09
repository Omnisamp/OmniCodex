plugins {
    kotlin("jvm") version "2.1.10"
    id("com.gradleup.shadow") version "9.0.0-beta12"
    id("com.modrinth.minotaur") version "2.8.7"
}

group = "com.omni"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.extendedclip.com/releases/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("org.xerial:sqlite-jdbc:3.45.3.0")
    testImplementation(kotlin("test"))
    testImplementation("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
    testImplementation("org.xerial:sqlite-jdbc:3.45.3.0")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

tasks {
    jar { enabled = false }

    test { useJUnitPlatform() }

    processResources {
        val props = mapOf("version" to project.version)
        inputs.properties(props)
        filesMatching("plugin.yml") { expand(props) }
    }

    shadowJar {
        archiveClassifier.set("")
        archiveFileName.set("OmniCodex-${project.version}.jar")
        relocate("kotlin", "com.salyvn.omnicodex.libs.kotlin")
        relocate("org.jetbrains.annotations", "com.salyvn.omnicodex.libs.annotations")
        relocate("org.intellij.lang.annotations", "com.salyvn.omnicodex.libs.intellij")
        exclude("META-INF/maven/**")
    }

    assemble { dependsOn(shadowJar) }
}

modrinth {
    token.set(System.getenv("MODRINTH_TOKEN") ?: "")
    projectId.set(System.getenv("MODRINTH_PROJECT_ID") ?: "omnicodex")
    versionNumber.set(project.version.toString())
    versionType.set("release")
    uploadFile.set(tasks.shadowJar)
    gameVersions.addAll("1.21", "1.21.1", "1.21.4", "1.21.5", "1.21.8", "1.21.11", "26.1")
    loaders.addAll("paper", "purpur", "folia")
    syncBodyFrom.set(rootProject.file("README.md").let { if (it.exists()) it.readText() else "" })
}
