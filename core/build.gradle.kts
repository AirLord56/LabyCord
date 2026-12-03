import net.labymod.labygradle.common.extension.LabyModAnnotationProcessorExtension.ReferenceType

repositories {
    mavenCentral()
}

dependencies {
    labyProcessor()
    api(project(":api"))

    // Minecraft 1.21.11 provides JNA at runtime; do not bundle a second native library.
    compileOnly("net.java.dev.jna:jna-platform:5.17.0")
}

labyModAnnotationProcessor {
    referenceType = ReferenceType.DEFAULT
}

// Standalone regression checks use the same JSON library as the Discord protocol code.
dependencies {
    add("testImplementation", "com.google.code.gson:gson:2.13.2")
    add("testRuntimeOnly", "net.java.dev.jna:jna-platform:5.17.0")
}

val regressionSources = extensions.getByType<org.gradle.api.tasks.SourceSetContainer>()
val regressionTasks = listOf("RegressionChecks", "VoiceTrackerChecks", "TranslationChecks", "WindowsTokenChecks").map { testClass ->
    tasks.register<JavaExec>("run$testClass") {
        dependsOn(tasks.named("testClasses"))
        classpath = regressionSources.getByName("test").runtimeClasspath
        mainClass.set("com.discordvoice.core.voice.$testClass")
        workingDir(projectDir)
    }
}
tasks.named("check") {
    dependsOn(regressionTasks)
}

// Standalone checks run through the JavaExec tasks above, not a JUnit runner.
tasks.named<org.gradle.api.tasks.testing.Test>("test") {
    exclude("**/*Checks*.class")
    failOnNoDiscoveredTests = false
}

tasks.named<org.gradle.api.tasks.compile.JavaCompile>("compileTestJava") {
    options.compilerArgs.add("-proc:none")
}
