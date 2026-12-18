// Runs the app's real OpenCV curve extraction on a laptop, against drawn test photos. No phone needed.
// From the repo root:  ./gradlew -p tools/vision-check test
// Result pictures (photo, binary, axes, ink, chosen, overlay per case) and results.txt land in build/vision-debug.
// Try a parameter over the whole set:  ./gradlew -p tools/vision-check test -Dparams=threshC=15,minPieceAreaFrac=0.002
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
tasks.test {
    useJUnit(); maxHeapSize = "1g"
    outputs.upToDateWhen { false }
    systemProperty("debugDir", System.getProperty("debugDir") ?: layout.buildDirectory.dir("vision-debug").get().asFile.path)
    systemProperty("params", System.getProperty("params") ?: "")
    testLogging { events("failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}
