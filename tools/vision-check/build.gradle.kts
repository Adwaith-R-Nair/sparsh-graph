// Runs the app's real OpenCV curve extraction on a laptop, against drawn test photos. No phone needed.
// From the repo root:  ./gradlew -p tools/vision-check test
// Result pictures (photo, binary, axes, ink, chosen, overlay per case) and results.txt land in build/vision-debug.
// Try a parameter over the whole set:  ./gradlew -p tools/vision-check test -Dparams=threshC=15,minPieceAreaFrac=0.002
// The hard benchmark (about 600 photos, a few minutes) is a separate task:  ./gradlew -p tools/vision-check bench
// Desktop OpenCV comes from org.openpnp (4.9.0); the app itself uses org.opencv 4.14.0 on Android.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
plugins { kotlin("jvm") version "2.2.10" }
repositories { mavenCentral() }
val app = rootDir.resolve("../../app/src").canonicalPath
sourceSets {
    main {
        kotlin.srcDir("$app/main/java/app/sparsh/graph/core")
        kotlin.srcDir("$app/main/java/app/sparsh/graph/vision")
        // the files in vision/ that need Android stay out of the laptop build
        kotlin.exclude("Contracts.kt", "HandCurveReader.kt", "TickReader.kt", "ExtractParamsLoader.kt")
    }
    test { kotlin.srcDir("$app/visionTest/kotlin") }
}
dependencies {
    implementation("org.openpnp:opencv:4.9.0-0")
    testImplementation("junit:junit:4.13.2")
}
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
// Shared by the fast run and the benchmark.
tasks.withType<Test>().configureEach {
    useJUnit(); maxHeapSize = "1g"
    outputs.upToDateWhen { false }
    systemProperty("debugDir", System.getProperty("debugDir") ?: layout.buildDirectory.dir("vision-debug").get().asFile.path)
    for (key in listOf("params", "bench.only", "bench.save", "bench.threads", "bench.maxWrongOk")) {
        systemProperty(key, System.getProperty(key) ?: "")
    }
    testLogging { events("failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}
// The fast run: the drawn cases of CurvePipelineLaptopTest, about half a minute.
tasks.test {
    filter { excludeTestsMatching("*RobustnessBenchmarkTest") }
}
// The hard benchmark: about 600 drawn photos scored against ground truth, a few minutes. Not part of "test".
//   ./gradlew -p tools/vision-check bench
// Options are listed at the top of RobustnessBenchmarkTest.kt. The table lands in build/vision-debug/bench/table.txt.
tasks.register<Test>("bench") {
    description = "Scores the curve extraction on about 600 synthetic photos."
    group = "verification"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    filter { includeTestsMatching("*RobustnessBenchmarkTest") }
    // the table is printed at the end of the run, also with -q
    testLogging { showStandardStreams = true; quiet { showStandardStreams = true } }
}
