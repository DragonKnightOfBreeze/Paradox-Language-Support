import icu.windea.pls.gradle.markdown.ChangelogSupport
import icu.windea.pls.gradle.markdown.MarkdownSupport
import org.jetbrains.intellij.platform.gradle.Constants.Configurations
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.intellij.platform.gradle.extensions.excludeCoroutines
import org.jetbrains.intellij.platform.gradle.extensions.excludeKotlinStdlib
import org.jetbrains.intellij.platform.gradle.tasks.GenerateLexerTask
import org.jetbrains.intellij.platform.gradle.tasks.GenerateParserTask
import org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm") // https://kotlinlang.org/docs/gradle.html
    id("org.jetbrains.kotlin.plugin.allopen")
    id("org.jetbrains.kotlin.plugin.serialization") // https://kotlinlang.org/docs/serialization.html
    id("org.jetbrains.intellij.platform") // https://github.com/JetBrains/intellij-platform-gradle-plugin
    id("org.jetbrains.intellij.platform.grammarkit") // https://github.com/JetBrains/intellij-platform-gradle-plugin
    id("org.jetbrains.kotlinx.kover") // https://github.com/Kotlin/kotlinx-kover
    // id("org.jetbrains.changelog") // https://github.com/JetBrains/gradle-changelog-plugin

    // Benchmark infrastructure (JMH-based)
    id("chronicle.benchmark")

    // CWT config source setup (download/unzip and include in JAR)
    id("chronicle.cwt-config")
}

val liteVersion = providers.gradleProperty("chronicle.is.lite").getOrElse("false").toBoolean()
val includeSqlite = providers.gradleProperty("chronicle.include.sqlite").getOrElse("true").toBoolean()

val excludesInJar = emptyList<String>()
val excludesInZip = buildList {
    if (liteVersion || !includeSqlite) add("lib/sqlite-jdbc-*.jar")
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

// Configure IntelliJ Platform Gradle Plugin
// Read more: https://github.com/JetBrains/intellij-platform-gradle-plugin
intellijPlatform {
    pluginConfiguration {
        name = providers.gradleProperty("pluginName")
        version = providers.gradleProperty("pluginVersion")

        description = MarkdownSupport.toHtml(projectDir.resolve("DESCRIPTION.md").readText())

        // Extract change notes for the current version from CHANGELOG.md and CHANGELOG_zh.md, then convert the result to HTML
        changeNotes = providers.gradleProperty("pluginVersion").map { pluginVersion ->
            val englishChangelogText = projectDir.resolve("CHANGELOG.md").readText()
            val chineseChangelogText = projectDir.resolve("CHANGELOG_zh.md").readText()
            val sectionText = ChangelogSupport.extractBilingualSectionForVersion(
                englishChangelog = englishChangelogText,
                chineseChangelog = chineseChangelogText,
                targetVersion = pluginVersion,
            )
            if (sectionText.isBlank()) "" else MarkdownSupport.toHtml(sectionText)
        }

        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            // untilBuild = providers.gradleProperty("pluginUntilBuild")
        }
    }

    // https://plugins.jetbrains.com/docs/intellij/plugin-signing.html
    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN_CHRONICLE")
        privateKey = providers.environmentVariable("PRIVATE_KEY_CHRONICLE")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD_CHRONICLE")
    }

    publishing {
        token = providers.environmentVariable("IDEA_TOKEN")
    }

    pluginVerification {
        failureLevel = listOf(
            VerifyPluginTask.FailureLevel.COMPATIBILITY_PROBLEMS, // not expected
            // VerifyPluginTask.FailureLevel.INTERNAL_API_USAGES, // have to use atm (few situations, but should be ignored by the verifier)
            VerifyPluginTask.FailureLevel.SCHEDULED_FOR_REMOVAL_API_USAGES, // not have to use atm
            VerifyPluginTask.FailureLevel.OVERRIDE_ONLY_API_USAGES, // not have to use atm
            VerifyPluginTask.FailureLevel.NON_EXTENDABLE_API_USAGES, // not have to use atm
        )

        ides {
            recommended()
        }
    }
}

// Configure Gradle Kover Plugin
// Read more: https://github.com/Kotlin/kotlinx-kover#configuration
kover {
    reports {
        total {
            xml {
                onCheck = true
            }
        }
    }
}

repositories {
    if (providers.environmentVariable("CI").orNull.toBoolean()) {
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
    }
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    // IntelliJ Platform Gradle Plugin Dependencies Extension
    // Read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-dependencies-extension.html
    intellijPlatform {
        val platformType = providers.gradleProperty("platformType")
        val platformVersion = providers.gradleProperty("platformVersion")
        val platformUseInstaller = providers.gradleProperty("platformUseInstaller").getOrElse("true").toBoolean()

        // The IDE installer does not provide EAP versions, so for EAP, we need to switch to the multi-platform archive (useInstaller = false).
        // https://github.com/JetBrains/intellij-platform-plugin
        create(platformType, platformVersion) { useInstaller = platformUseInstaller }

        pluginVerifier()

        testFramework(TestFrameworkType.Platform)

        bundledPlugins("com.intellij.platform.images")
        bundledPlugins("com.intellij.modules.jna")
        bundledPlugins("com.intellij.modules.json")
        bundledPlugins("org.intellij.plugins.markdown")
        bundledPlugins("com.intellij.diagram")

        // For reference only
        bundledPlugins("com.intellij.java")
        bundledPlugins("org.jetbrains.kotlin")
        // bundledPlugins("JavaScript")
        // bundledPlugins("tslint")

        // TranslationPlugin - https://github.com/YiiGuxing/TranslationPlugin
        plugin("cn.yiiguxing.plugin.translate:3.8.0")
    }

    // kotlin test junit - https://kotlinlang.org
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit") {
        // The exclusion here is necessary, see: https://github.com/JetBrains/intellij-platform-gradle-plugin/issues/2188
        excludeKotlinStdlib()
        excludeCoroutines()
    }
    // junit - https://github.com/junit-team/junit4
    testImplementation("junit:junit:4.13.2")
    // opentest4j - https://github.com/ota4j-team/opentest4j
    testImplementation("org.opentest4j:opentest4j:1.3.0")

    // Caffeine - https://github.com/ben-manes/caffeine
    implementation("com.github.ben-manes.caffeine:caffeine:3.3.1") {
        exclude(group = "com.google.errorprone", module = "error_prone_annotations")
        exclude(group = "org.jspecify", module = "jspecify")
    }

    // TwelveMonkeys - https://github.com/haraldk/TwelveMonkeys
    implementation("com.twelvemonkeys.imageio:imageio-dds:3.15.3")
    implementation("com.twelvemonkeys.imageio:imageio-tga:3.15.3")

    // javassist - https://github.com/jboss-javassist/javassist
    implementation("org.javassist:javassist:3.33.0-GA")

    // Persistence

    // sqlite - https://github.com/xerial/sqlite-jdbc
    runtimeOnly("org.xerial:sqlite-jdbc:3.54.1.0")
    // ktorm - https://www.ktorm.org/
    implementation("org.ktorm:ktorm-core:4.2.1") {
        exclude(group = "org.jetbrains.kotlin")
    }
    implementation("org.ktorm:ktorm-support-sqlite:4.2.1") {
        exclude(group = "org.jetbrains.kotlin")
    }

    // Compile only

    // kotlinx-serialization - https://github.com/Kotlin/kotlinx.serialization
    // Provided by IntelliJ Platform (1.11.0) at runtime
    compileOnly("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")

    compileOnly("com.google.errorprone:error_prone_annotations:2.52.0")
    compileOnly("org.jspecify:jspecify:1.0.1")
    compileOnly("org.slf4j:slf4j-api:2.0.20")
    compileOnly("org.jetbrains:annotations:26.1.0")

    // JMH Compile only

    // Some dependencies are provided by IntelliJ Platform at runtime, but benchmarks run outside the IDE, so need them explicitly
    jmh(kotlin("stdlib"))
    jmh("com.google.guava:guava:33.7.2-jre")
    jmh("it.unimi.dsi:fastutil:8.5.19")

    // Rereference only

    // byte-buddy - https://github.com/raphw/byte-buddy
    testImplementation("net.bytebuddy:byte-buddy:1.18.17")
    testImplementation("net.bytebuddy:byte-buddy-agent:1.18.17")

    // jte - https://github.com/casid/jte
    testImplementation("gg.jte:jte:3.2.5")
    testCompileOnly("gg.jte:jte-kotlin:3.2.4")

    // pebble - https://github.com/PebbleTemplates/pebble
    testImplementation("io.pebbletemplates:pebble:4.2.1") {
        exclude(group = "org.slf4j", module = "slf4j-api")
    }
}

sourceSets {
    main {
        java.srcDirs("src/main/java", "src/main/kotlin", "src/main/gen")
        resources.srcDirs("src/main/resources")
    }
    test {
        java.srcDirs("src/test/java", "src/test/kotlin")
        resources.srcDirs("src/test/resources")
    }
}

kotlin {
    val jdkVersion = providers.gradleProperty("jdkVersion")

    jvmToolchain(jdkVersion.get().toInt())
    // https://kotlinlang.org/docs/gradle-compiler-options.html#all-compiler-options
    // https://kotlinlang.org/docs/compiler-reference.html
    compilerOptions {
        javaParameters = true
        jvmTarget = JvmTarget.fromTarget(jdkVersion.get())
        optIn.addAll(
            "kotlin.RequiresOptIn",
            "kotlin.ExperimentalStdlibApi",
            "kotlin.io.path.ExperimentalPathApi",
            "kotlinx.serialization.ExperimentalSerializationApi",
        )
        freeCompilerArgs.addAll(
            "-java-parameters",
            "-Xno-call-assertions", // disable not-null check to optimize performance
            "-Xno-receiver-assertions", // disable not-null check to optimize performance
            "-Xno-param-assertions", // disable not-null check to optimize performance
            "-jvm-default=no-compatibility", // equivalent to the deprecated -Xjvm-default=all (default methods without compatibility bridges)
            "-XXLanguage:+MultiDollarInterpolation",
            "-Xwhen-expressions=indy", // see: https://kotlinlang.org/docs/whatsnew2220.html#kotlin-jvm-support-invokedynamic-with-when-expressions
            "-Xname-based-destructuring=only-syntax", // see: https://kotlinlang.org/docs/whatsnew2320.html#name-based-destructuring
            "-Xcollection-literals", // see: https://kotlinlang.org/docs/whatsnew24.html#support-for-collection-literals
        )
    }
}

allOpen {
    annotation("org.openjdk.jmh.annotations.State")
}

tasks {
    withType<Copy> {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
    withType<AbstractArchiveTask> {
        // Rename the plugin archive
        archiveBaseName = providers.gradleProperty("pluginPackageName")
    }
    jar {
        // Include project docs and license
        from("README_zh.md", "README.md", "LICENSE", "NOTICE")
        // Exclude specific files
        excludesInJar.forEach { exclude(it) }
    }
    instrumentedJar {
        // Exclude specific files
        excludesInJar.forEach { exclude(it) }
    }
    patchPluginXml {
        if (liteVersion) pluginVersion = providers.gradleProperty("pluginVersion").get() + "-lite"
    }
    buildPlugin {
        if (liteVersion) archiveVersion = providers.gradleProperty("pluginVersion").get() + "-lite"
        // Exclude specific files
        excludesInZip.forEach { exclude(it) }
    }
    runIde {
        jvmArgs("-Xmx4096m")

        systemProperty("idea.is.internal", "true")
        systemProperty("ide.slow.operations.assertion", "false")
        // systemProperty("idea.log.debug.categories", "icu.windea.pls")
    }
    withType<Test> {
        useJUnit()

        systemProperty("idea.is.internal", "true")
        systemProperty("ide.slow.operations.assertion", "false")
        // systemProperty("idea.log.debug.categories", "icu.windea.pls")

        // Forward all command-line -D properties that start with "chronicle.test."
        System.getProperties().stringPropertyNames()
            .filter { it.startsWith("chronicle.test.") }
            .forEach { k -> systemProperty(k, System.getProperty(k)) }
    }
    withType<AbstractArchiveTask> {
        // Ensure the latest built-in config files are read
        // Keep archive entry timestamps consistent with file write times (not normalized to a constant)
        // https://docs.gradle.org/current/userguide/working_with_files.html#sec:reproducible_archives
        isPreserveFileTimestamps = true
    }

    // Grammar-Kit & JFlex generation tasks
    // The default `generateLexer` / `generateParser` tasks are not bound to a single source file
    // in this multi-grammar project, so register named tasks for each grammar instead.

    val lexerTasks = listOf(
        "generateParadoxScriptLexer" to "src/main/kotlin/icu/windea/pls/script/ParadoxScript.flex",
        "generateParadoxScriptInlineMathLexer" to "src/main/kotlin/icu/windea/pls/script/ParadoxScript.InlineMath.flex",
        "generateParadoxLocalisationLexer" to "src/main/kotlin/icu/windea/pls/localisation/ParadoxLocalisation.flex",
        "generateParadoxLocalisationTextLexer" to "src/main/kotlin/icu/windea/pls/localisation/ParadoxLocalisation.Text.flex",
        "generateParadoxCsvLexer" to "src/main/kotlin/icu/windea/pls/csv/ParadoxCsv.flex",
        "generateCwtLexer" to "src/main/kotlin/icu/windea/pls/cwt/Cwt.flex",
    )
    val parserTasks = listOf(
        Triple(
            "generateParadoxScriptParser",
            "src/main/kotlin/icu/windea/pls/script/ParadoxScript.bnf",
            "icu/windea/pls/script/parser/ParadoxScriptParser.java" to "icu/windea/pls/script/psi",
        ),
        Triple(
            "generateParadoxLocalisationParser",
            "src/main/kotlin/icu/windea/pls/localisation/ParadoxLocalisation.bnf",
            "icu/windea/pls/localisation/parser/ParadoxLocalisationParser.java" to "icu/windea/pls/localisation/psi",
        ),
        Triple(
            "generateParadoxCsvParser",
            "src/main/kotlin/icu/windea/pls/csv/ParadoxCsv.bnf",
            "icu/windea/pls/csv/parser/ParadoxCsvParser.java" to "icu/windea/pls/csv/psi",
        ),
        Triple(
            "generateCwtParser",
            "src/main/kotlin/icu/windea/pls/cwt/Cwt.bnf",
            "icu/windea/pls/cwt/parser/CwtParser.java" to "icu/windea/pls/cwt/psi",
        ),
    )

    lexerTasks.forEach { (taskName, sourcePath) ->
        register<GenerateLexerTask>(taskName) {
            group = "grammar kit"
            description = "Generate the lexer for ${sourcePath.substringAfterLast('/')}."
            sourceFile.set(file(sourcePath))
            targetRootOutputDir.set(file("src/main/gen"))
            purgeOldFiles.set(false)
            skeleton.set(file("idea-flex.skeleton"))
            classpath += configurations[Configurations.INTELLIJ_PLATFORM_JFLEX]
        }
    }
    parserTasks.forEach { (taskName, sourcePath, outputPaths) ->
        val (pathToParser, pathToPsiRoot) = outputPaths
        register<GenerateParserTask>(taskName) {
            group = "grammar kit"
            description = "Generate the parser for ${sourcePath.substringAfterLast('/')}."
            sourceFile.set(file(sourcePath))
            targetRootOutputDir.set(file("src/main/gen"))
            purgeOldFiles.set(false)
            this.pathToParser.set(pathToParser)
            this.pathToPsiRoot.set(pathToPsiRoot)
            classpath += configurations[Configurations.INTELLIJ_PLATFORM_GRAMMAR_KIT] +
                configurations[Configurations.INTELLIJ_PLATFORM_CLASSPATH]
        }
    }

    register("generateLexers") {
        group = "grammar kit"
        description = "Generate all lexers."
        dependsOn(lexerTasks.map { it.first })
    }
    register("generateParsers") {
        group = "grammar kit"
        description = "Generate all parsers."
        dependsOn(parserTasks.map { it.first })
    }
    register("generateGrammars") {
        group = "grammar kit"
        description = "Generate all lexers and parsers."
        dependsOn("generateLexers", "generateParsers")
    }

    register("generateReleaseNotes") {
        group = "publishing"
        description = "Generate bilingual GitHub Release Notes from CHANGELOG.md and CHANGELOG_zh.md."

        val englishChangelogFile = layout.projectDirectory.file("CHANGELOG.md")
        val chineseChangelogFile = layout.projectDirectory.file("CHANGELOG_zh.md")
        val pluginVersionProp = providers.gradleProperty("pluginVersion")
        val repoUrlProp = providers.gradleProperty("pluginRepositoryUrl")
        val releaseVersionProp = providers.gradleProperty("releaseVersion").orElse(pluginVersionProp)
        val roadmapRefProp = providers.gradleProperty("roadmapRef").orElse(releaseVersionProp.map { "v$it" })
        val extraNotesFileProp = providers.gradleProperty("extraNotesFile")
        val outputFileProp = providers.gradleProperty("outputFile")

        doLast {
            val englishChangelogText = englishChangelogFile.asFile.readText()
            val chineseChangelogText = chineseChangelogFile.asFile.readText()
            val targetVersion = releaseVersionProp.get().removePrefix("v")
            val roadmapRef = roadmapRefProp.get()
            val repositoryUrl = repoUrlProp.get()
            val extraNotes = extraNotesFileProp.orNull
                ?.takeIf { it.isNotBlank() }
                ?.let { file(it) }
                ?.takeIf { it.isFile }
                ?.readText()

            val roadmapVersion = targetVersion.substringBefore('-')
            val hasVersionRoadmap = layout.projectDirectory
                .file("documents/notes/roadmap/v$roadmapVersion.md")
                .asFile
                .isFile

            val notes = ChangelogSupport.buildGitHubReleaseNotes(
                englishChangelog = englishChangelogText,
                chineseChangelog = chineseChangelogText,
                targetVersion = targetVersion,
                repositoryUrl = repositoryUrl,
                roadmapRef = roadmapRef,
                extraNotes = extraNotes,
                hasVersionRoadmap = hasVersionRoadmap,
            )

            val outputPath = outputFileProp.orNull?.takeIf { it.isNotBlank() }
            if (outputPath != null) {
                val outFile = file(outputPath)
                outFile.parentFile?.mkdirs()
                outFile.writeText(notes + "\n")
                logger.lifecycle("Generated release notes: ${outFile.absolutePath}")
            } else {
                println(notes)
            }
        }
    }
}
