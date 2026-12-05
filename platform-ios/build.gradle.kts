plugins {
    `java-library`
    id("org.jmonkeyengine.nativeimage") version "3.10.0-stable"
    id("org.ngengine.libjglios") version "0.11"
}
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}
tasks.withType<JavaCompile>().configureEach { options.release.set(11) }
iOS {
    mainClass.set("com.crumbshift.ios.IosLauncher")
    bundleId.set("com.crumbshift")
    appName.set(providers.gradleProperty("jmeGameTitle"))
    appIcon.set(rootProject.file("icon.png"))
    assets.from(rootProject.file("game-assets/src/main/assets"))
}
val useLegacyIos = providers.gradleProperty("jmeIosLegacy").map { it.toBooleanStrict() }.getOrElse(false)
dependencies {
    implementation(project(":app"))
    if (useLegacyIos) {
        implementation("org.jmonkeyengine:jme3-ios:3.10.0-stable") {
            exclude(group = "org.ngengine", module = "libjglios-core-ios")
            exclude(group = "org.ngengine", module = "libjglios-gles-ios")
            exclude(group = "org.ngengine", module = "libjglios-sdl3-ios")
            exclude(group = "org.ngengine", module = "libjglios-openal-ios")
            exclude(group = "org.ngengine", module = "libjglios-angle-ios")
        }
        implementation("org.ngengine:libjglios-legacy-core-ios:0.11")
        implementation("org.ngengine:libjglios-legacy-gles-ios:0.11")
        implementation("org.ngengine:libjglios-sdl3-ios:0.11")
        implementation("org.ngengine:libjglios-openal-ios:0.11")

    } else {
        implementation("org.jmonkeyengine:jme3-ios:3.10.0-stable")

    }
}
