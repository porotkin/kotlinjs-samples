plugins {
    kotlin("multiplatform")
}

kotlin {
    js {
        browser()
        binaries.executable()

        compilerOptions {
            target = "es2020"
        }
    }
}
