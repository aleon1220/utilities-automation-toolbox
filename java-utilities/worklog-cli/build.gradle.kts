/*
 * Gradle build configuration for the worklog-cli Java CLI application.
 */

import org.gradle.external.javadoc.StandardJavadocDocletOptions

plugins {
  java
  application
  // https://plugins.gradle.org/plugin/com.gradleup.shadow
  alias(libs.plugins.shadow)
  alias(libs.plugins.axion)
  jacoco
}

application { mainClass.set("org.utils.WorkLogConfig") }

repositories {
  // Use Maven Central for resolving dependencies.
  mavenCentral()
}

dependencies {
  implementation(libs.picocli.core)
  annotationProcessor(libs.picocli.codegen)
  testImplementation(libs.assertj.core)
}

testing {
  suites {
    // Configure the built-in test suite
    named<JvmTestSuite>("test") {
            useJUnitJupiter(libs.versions.jupiter)
        }
  }
}

tasks.test {
  finalizedBy(tasks.jacocoTestReport) // report is always generated after tests run
}

tasks.jacocoTestReport {
  dependsOn(tasks.test)
  reports {
    xml.required.set(true)
    html.required.set(true)
  }
  finalizedBy(tasks.jacocoTestCoverageVerification)
}

tasks.jacocoTestCoverageVerification {
  violationRules {
    rule {
      includes = listOf("org.utils.WorkLogConfig*")
      limit { minimum = "0.80".toBigDecimal() }
    }
  }
}

// Apply a specific Java toolchain to ease working on different environments.
java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }

tasks.javadoc {
  isFailOnError = true
  (options as StandardJavadocDocletOptions).apply {
    encoding = "UTF-8"
    charSet = "UTF-8"
    docEncoding = "UTF-8"
    windowTitle = "WorkLog CLI API"
    docTitle = "WorkLog CLI API"
    quiet()
    addBooleanOption("Xdoclint:all", true)
    addBooleanOption("Werror", true)
  }
}

// Configure the Semantic Versioning behavior
scmVersion {
  // Auto-detect commit types to determine the NEXT version
  // - Commits with "feat:" = MINOR bump
  // - Commits with "fix:" (or default) = PATCH bump
  // - MAJOR bumps remain manual (via explicit tagging)
  // useHighestVersion.set(true)
  // Automatically append -SNAPSHOT if the current commit doesn't have a tag
  tag { prefix.set("v") }
  versionIncrementer("incrementPatch")
}

// 3. Bind the calculated Git version to the Gradle project
version = scmVersion.version

// Optional: standard group configuration
group = "org.aleon1220.utilities"

val resolvedVersion = project.version.toString()

tasks.withType<Jar>().configureEach {
  // Enable reproducible archives for consistent DevOps artifact generation
  isReproducibleFileOrder = true
  // preserveFileTimestamps = false
  manifest {
    attributes(
      "Implementation-Title" to project.name,
      "Implementation-Version" to resolvedVersion,
    )
  }
}

tasks.register("getVersion") {
  // Description helps document the task if you run ./gradlew tasks
  description = "Prints the raw project version for script consumption"
  group = "help"
  val projectVersion = project.version.toString()
  doLast { print(projectVersion) }
}

tasks.register("hybridRelease") {
  description = "Updates files for release and prints the Git commands to manually sign and push."
  group = "release"
  // Capture variables at configuration time to support Gradle Configuration Cache
  val currentVer = project.version.toString()

  doLast {
    println("\n🚀 ✨ === Hybrid Release Executing === ✨ 🚀")
    val branchProcess = ProcessBuilder("git", "rev-parse", "--abbrev-ref", "HEAD").start()
    val branch = branchProcess.inputStream.bufferedReader().readText().trim()

    if (branch == "main") {
      println("🏷️  Creating tag v$currentVer for branch $branch ...")
      // ProcessBuilder("git", "tag", "--sign", "v$currentVer", "--message", "Release v$currentVer")
      //     .inheritIO().start().waitFor()
      // ProcessBuilder("bash", "-c", "git push && git push --tags")
      //     .inheritIO().start().waitFor()
      println("🏷️ Using WSL from windows??? Create manually tag current version v$currentVer")
      println("🏷️  git tag --sign v$currentVer --message \"used Google Antigravity\" ")
      println("🏷️ git -c core.sshCommand=\"/usr/bin/ssh -i ~/.ssh/id_rsa_personal\" push && git -c core.sshCommand=\"/usr/bin/ssh -i ~/.ssh/id_rsa_personal\" push --tags")
      println("🏷️ Linux now signs with a Yubi Key containing the GPG key. Manually tag current version v$currentVer")
      println("git add . ; git commit --gpg-sign --signoff ; git push ")
    } else {
      println("⚠️  Not on 'main' branch (current: $branch). Skipping auto tag and push.")
    }

    println("--------------------------------------------------")
    println("🏃 Extra commands (Suggestions):")
    println("➕ 📝 README last minute edits ")
    println("Avoid doing this after tagging, as it will require a new tag.")
    println("git add . ; git commit --gpg-sign --signoff ; git push ")
    println("📝  --message release: bump version to $currentVer ")
    println("--------------------------------------------------")
    println("🎉  Happy Releasing! 🥳")
  }
}

