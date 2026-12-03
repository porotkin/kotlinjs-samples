# K/JS: `per-file` dev Webpack 5 startup crash (`VOID` undefined)

Starting in Kotlin `2.5.0` (after KT-89682), a minimal Kotlin/JS project using
`kotlin.js.ir.output.granularity=per-file` crashes at startup when bundled with Webpack 5 in development mode
(including `jsBrowserDevelopmentWebpack`, `jsBrowserDevelopmentRun`, and `jsBrowserTest` via Karma):

```kotlin
fun main() {
    println("ok")
}
```

## Steps to reproduce

```bash
./gradlew :kotlin-js-per-file-webpack-crash:jsBrowserDevelopmentWebpack
node kotlin-js-per-file-webpack-crash/build/kotlin-webpack/js/developmentExecutable/kotlin-js-per-file-webpack-crash.js
```

**Expected:** `ok`

**Actual:**

```
TypeError: Cannot read properties of undefined (reading 'VOID3gxj6tk5isa35')
    at boxApply (kotlin-js-per-file-webpack-crash.js:...)
    at createThis (kotlin-js-per-file-webpack-crash.js:...)
    at $.new_kotlin_Unit_6sap86_k$ (kotlin-js-per-file-webpack-crash.js:...)
    at ./kotlin/kotlin-kotlin-stdlib/kotlin/Unit.mjs
    at __webpack_require__
    at ./kotlin/kotlin-kotlin-stdlib/kotlin/Primitives.mjs
    at __webpack_require__
    at ./kotlin/kotlin-kotlin-stdlib/kotlin/js/typeCheckUtils.mjs
    at __webpack_require__
    at ./kotlin/kotlin-kotlin-stdlib/kotlin/js/coreRuntime.mjs
```

Unbundled native ESM and production Webpack both print `ok`:

```bash
node kotlin-js-per-file-webpack-crash/build/compileSync/js/main/developmentExecutable/kotlin/kotlinjs-samples-kotlin-js-per-file-webpack-crash.mjs

./gradlew :kotlin-js-per-file-webpack-crash:jsBrowserProductionWebpack
node kotlin-js-per-file-webpack-crash/build/kotlin-webpack/js/productionExecutable/kotlin-js-per-file-webpack-crash.js
```

## Cause

1. In dev mode, `kotlin-kotlin-stdlib/kotlin/Unit.mjs` eagerly initializes `Unit$instance` at module top level:
   `Unit$instance = Unit().new_kotlin_Unit_6sap86_k$();`, calling `createThis` -> `boxApply` in `./js/coreRuntime.mjs`,
   which reads `VOID` imported from `./void.mjs`. (In production, `ES6PrimaryConstructorOptimizationLowering` optimizes
   this to `new (Unit())()`, so `Unit.mjs` does not call into `coreRuntime.mjs`.)
2. In `per-file` mode, `coreRuntime.mjs` imports `./typeCheckUtils.mjs` and `./bitUtils.mjs` **before** `./void.mjs`.
3. Those imports cycle back to `Unit.mjs` (`typeCheckUtils.mjs -> Primitives.mjs -> Unit.mjs` and `bitUtils.mjs -> Unit.mjs`
   on `es2015`; `bitUtils.mjs -> numberConversion.mjs -> longAsBigInt.mjs -> ULong.mjs -> Unit.mjs` and `bitUtils.mjs -> Unit.mjs`
   on `es2020`).
4. Webpack 5 compiles ESM imports into sequential `__webpack_require__` calls at the top of `coreRuntime.mjs`. When
   `Unit.mjs` runs eagerly during an earlier `__webpack_require__`, `coreRuntime.mjs` has not yet evaluated
   `__webpack_require__("./void.mjs")`, so the module object holding `VOID` is still `undefined`.

## Workaround

Move `import { VOID... } from './void.mjs';` before all other imports in `kotlin-kotlin-stdlib/kotlin/js/coreRuntime.mjs`
after `*CompileSync`, or switch from `per-file` to `whole-program` granularity.
