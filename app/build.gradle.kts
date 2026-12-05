plugins { `java-library` }
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}
tasks.withType<JavaCompile>().configureEach {
    options.release.set(11)
    options.encoding = "UTF-8"
}
dependencies {
    api("org.jmonkeyengine:jme3-core:3.10.0-stable")
    implementation("org.jmonkeyengine:jme3-plugins-json:3.10.0-stable")
    implementation("org.jmonkeyengine:jme3-plugins-json-gson:3.10.0-stable")
    runtimeOnly("org.jmonkeyengine:jme3-jogg:3.10.0-stable")
    implementation("org.jmonkeyengine:jme3-effects:3.10.0-stable")
    implementation("org.jmonkeyengine:jme3-jbullet:3.10.0-stable")
    implementation("org.jmonkeyengine:jme3-networking:3.10.0-stable")
    implementation("org.jmonkeyengine:jme3-niftygui:3.10.0-stable")
    implementation("org.jmonkeyengine:jme3-plugins:3.10.0-stable")
    implementation("org.jmonkeyengine:jme3-terrain:3.10.0-stable")
    implementation("org.jmonkeyengine:jme3-saferallocator:3.10.0-stable")

    // jME 3.10 requests older SaferAlloc artifacts. Upgrade the Java binding and its matching natives together.
    constraints {
        val saferAllocVersion = "0.0.12"
        implementation("org.ngengine:saferalloc:$saferAllocVersion")
        for (target in listOf("windows-x86_64", "windows-aarch64", "linux-x86_64", "linux-aarch64",
                "macos-x86_64", "macos-aarch64", "android", "ios")) {
            runtimeOnly("org.ngengine:saferalloc-natives-$target:$saferAllocVersion")
        }
    }
    // SaferAlloc 0.0.12 declares both bootstrap modules compileOnly.
    val nativeBootstrapVersion = "0.1.5"
    runtimeOnly("org.jmonkeyengine:native-loader:$nativeBootstrapVersion")
    runtimeOnly("org.jmonkeyengine:native-os:$nativeBootstrapVersion")

    implementation("com.simsilica:lemur:1.16.0") {
        exclude(group = "org.jmonkeyengine", module = "jme3-core")
    }
    runtimeOnly("com.google.guava:guava:19.0")
    runtimeOnly("org.slf4j:slf4j-api:1.7.32")

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
