plugins { java; application }

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
dependencies {
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:1.9.22")
    testImplementation("junit:junit:4.13.2")
}
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
tasks.test {
    useJUnit()
    maxHeapSize = "512m"
    // Android shared storage cannot create symlinks. Use the host JVM temp filesystem.
    val nativeTmp = providers.systemProperty("java.io.tmpdir").get()
    systemProperty("java.io.tmpdir", nativeTmp)
    testLogging { events("passed", "failed", "skipped") }
}
val lintBoundaries by tasks.registering(JavaExec::class) {
    group = "verification"
    description = "Check project Kotlin AST deep-module boundaries (no Android build)."
    dependsOn(tasks.classes)
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("boundaries.BoundaryCheck")
    maxHeapSize = "512m"
    val targetRoot = providers.gradleProperty("boundaryRoot").orElse(rootProject.projectDir.absolutePath)
    args("check", targetRoot.get())
}
tasks.named("check") { dependsOn(lintBoundaries) }
// Optional direct CLI launcher; installation writes only beneath this module's build/.
application { mainClass.set("boundaries.BoundaryCheck") }
