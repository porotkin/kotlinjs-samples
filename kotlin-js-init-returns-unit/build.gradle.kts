plugins {
    kotlin("multiplatform")
}

kotlin {
    js {
        nodejs()
        binaries.executable()

        compilerOptions {
            target = "es2015"
        }
    }
}
