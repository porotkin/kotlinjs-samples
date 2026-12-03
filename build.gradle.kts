import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpack

plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jsPlainObjects) apply false
}

subprojects {
    plugins.withType<NodeJsPlugin> {
        tasks.withType<KotlinWebpack>().configureEach {
            dependsOn(tasks.named("kotlinNodeJsSetup"))
        }
    }
}

tasks.wrapper {
    gradleVersion = "9.8.2"
}
