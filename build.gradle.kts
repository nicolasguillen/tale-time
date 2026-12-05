plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidKmpLibrary) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room3) apply false
}

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    extensions.configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        version.set(
            rootProject.extensions
                .getByType<VersionCatalogsExtension>()
                .named("libs")
                .findVersion("ktlint")
                .get()
                .requiredVersion,
        )
        filter {
            exclude { it.file.path.contains("/build/") }
        }
    }

    // detekt's default rules, tuned for Compose, plus the project's own (a file over 600 lines), in detekt/: what each
    // module had before is in its baseline there (docs/app.md, "Detekt").
    apply(plugin = "dev.detekt")
    extensions.configure<dev.detekt.gradle.extensions.DetektExtension> {
        buildUponDefaultConfig.set(true)
        config.setFrom(rootProject.file("detekt/detekt.yml"))
        baseline.set(rootProject.file("detekt/baseline-$name.xml"))
        basePath.set(rootProject.layout.projectDirectory)
        source.setFrom("src")
    }
    if (path != ":detekt-rules") {
        dependencies { "detektPlugins"(project(":detekt-rules")) }
    }
}
