import io.github.classgraph.ClassGraph
import org.gradle.jvm.tasks.Jar
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath("io.github.classgraph:classgraph:6.0.3")
    }
}

plugins {
    id("net.fabricmc.fabric-loom")
    kotlin("jvm")
}

@CacheableTask
abstract class GenerateDiscoveryIndex : DefaultTask() {
    @get:Classpath
    abstract val classDirectories: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val indexDirectory = outputDirectory.dir("META-INF/quoi").get().asFile
        indexDirectory.mkdirs()

        ClassGraph()
            .enableClasspathEntries(classDirectories.files.filter { it.isDirectory }.map { it.toURI() })
            .disableNestedJarScanning()
            .enableClassInfo()
            .enableAnnotationInfo()
            .acceptPackages("quoi")
            .scan()
            .use { scan ->
                val modules = scan.getAllSubclasses("quoi.module.Module")
                    .filter { !it.isAbstract && it.name.startsWith("quoi.module.impl.") }
                val initializers = scan.getClassesWithAnnotation("quoi.annotations.Init")
                indexDirectory.resolve("modules").writeText(modules.names.joinToString("\n"))
                indexDirectory.resolve("initializers").writeText(initializers.names.joinToString("\n"))
            }
    }
}

val mcVersion = findProperty("minecraft_version")?.toString() ?: sc.current.version
val modVersion = providers.gradleProperty("mod_version").get()
val archivesBaseName = providers.gradleProperty("archives_base_name").get()
val usesSharedSources = sc.current.isActive

sourceSets.named("main") {
    val classes = output.classesDirs
    val generateDiscoveryIndex = tasks.register<GenerateDiscoveryIndex>("generateDiscoveryIndex") {
        classDirectories.from(classes)
        outputDirectory.set(layout.buildDirectory.dir("generated/discovery-index"))
    }
    output.dir(generateDiscoveryIndex)

    // Mixins whose target exists only in some versions. Stonecutter skips excluded files
    // when switching the active version, so these files must not contain version comments.
    val version = sc.current.parsed
    val mixinIsAvailable = mapOf(
        "LegacyItemInHandRendererMixin" to (version < "26.3"),
        "FirstPersonHandsAndItemsMixin" to (version >= "26.3"),
        "ItemInHandRendererMixin" to (version >= "26.3"),
        "LegacyArmSwingMixin" to (version >= "26.3" && version < "26.4"),
        "ArmSwingMixin" to (version >= "26.4"),
        "OverlayLevelRendererMixin" to (version >= "26.3"),
        "OverlayQuadSortingMixin" to (version >= "26.3"),
        "LevelExtractorMixin" to (version >= "26.3"),
        "SlotWidgetMixin" to (version >= "26.4"),
    )
    java.exclude(mixinIsAvailable.filterValues { !it }.keys.map { "quoi/mixins/$it.java" })
}

version = "$modVersion+$mcVersion"

base {
    archivesName.set(archivesBaseName)
}

repositories {
    mavenCentral()
    maven("https://pkgs.dev.azure.com/djtheredstoner/DevAuth/_packaging/public/maven/v1") {
        content {
            includeGroup("me.djtheredstoner")
        }
    }
    maven("https://maven.terraformersmc.com/") {
        content {
            includeGroup("com.terraformersmc")
        }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")

    implementation("net.fabricmc:fabric-loader:${property("loader_version")}")
    implementation("net.fabricmc:fabric-language-kotlin:${property("fabric_kotlin_version")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")
    runtimeOnly(libs.devauth.fabric)
    runtimeOnly(libs.httpclient)
    if (sc.current.parsed >= "26.3") {
        runtimeOnly(libs.mixinextras.fabric)
    }
    compileOnly("com.terraformersmc:modmenu:${property("modmenu_version")}")

    testImplementation(platform(libs.junit.bom))
    testImplementation(kotlin("test-junit5"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

loom {
    mods.register("quoi") { sourceSet("main") }

    runs {
        named("client") {
            generateRunConfig.set(true)
            runDirectory.set(layout.projectDirectory.dir(providers.gradleProperty("run_directory").orElse("run").get()))
            jvmArguments.addAll(
                "-Dmixin.debug.export=true",
                // stops the start when an injection no longer matches
                "-Dmixin.debug.countInjections=true",
                "-Ddevauth.configDir=${rootProject.file(".devauth").absolutePath}",
                "-XX:+AllowEnhancedClassRedefinition",
                "-XX:+IgnoreUnrecognizedVMOptions",
            )
        }

        named("server") {
            generateRunConfig.set(false)
        }
    }

    accessWidenerPath.set(rootProject.file("src/main/resources/quoi.accesswidener"))
}

tasks {
    test {
        useJUnitPlatform()
        // JOML otherwise calls sun.misc.Unsafe methods that are deprecated for removal.
        systemProperty("joml.nounsafe", "true")
    }

    register<Sync>("collectJar") {
        group = "build"
        description = "Collects this Minecraft version's JAR in the root build/libs directory."
        outputs.upToDateWhen { false }
        from(named<Jar>("jar").flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.dir("libs/${sc.current.project}"))
    }

    processResources {
        val properties = listOf(
            "mod_id",
            "mod_version",
            "mod_name",
            "loader_version",
            "fabric_api_version",
            "minecraft_dependency",
            "fabric_kotlin_version",
        ).associateWith { project.property(it).toString() }

        inputs.properties(properties)

        filesMatching("fabric.mod.json") {
            expand(properties)
        }
    }

    withType<KotlinCompile>().configureEach {
        // Kotlin's incremental cache stores source paths. Switching Stonecutter's
        // source directory must invalidate it even when relative paths are equal.
        inputs.property("stonecutterUsesSharedSources", usesSharedSources)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_25)
            freeCompilerArgs.addAll("-Xlambdas=class", "-Wextra")
        }
    }

    withType<JavaCompile>().configureEach {
        options.release.set(25)
        options.encoding = "UTF-8"
        options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:unchecked"))
    }

    named<Jar>("jar") {
        from(rootProject.file("LICENSE")) {
            rename("LICENSE", "LICENSE_$archivesBaseName")
        }
        from(rootProject.file("THIRD_PARTY_NOTICES.md")) {
            into("META-INF/licenses/$archivesBaseName")
        }
        from(rootProject.file("licenses")) {
            into("META-INF/licenses/$archivesBaseName")
        }
    }
}

kotlin {
    jvmToolchain(25)
}
