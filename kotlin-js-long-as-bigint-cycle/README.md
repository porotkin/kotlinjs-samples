# K/JS (`es2020` / `-Xes-long-as-bigint`): stdlib circular imports between `numberConversion.mjs`, `longAsBigInt.mjs`, `ULong.mjs`, and `boxedLong.mjs`

With `target = "es2020"` (which enables `-Xes-long-as-bigint`) and `kotlin.js.ir.output.granularity=per-file` in Kotlin `2.5.0`,
`longAsBigInt.mjs` forms circular import cycles with `numberConversion.mjs` and `ULong.mjs`, and `ULong.mjs` also pulls in
`boxedLong.mjs`. Even a trivial `fun main() { println("ok") }` pulls the unsigned integer types and `boxedLong.mjs` into
`coreRuntime.mjs`'s startup graph and crashes under Webpack 5 dev bundling.

## Steps to reproduce

```bash
./gradlew :kotlin-js-long-as-bigint-cycle:jsBrowserDevelopmentWebpack
node kotlin-js-long-as-bigint-cycle/build/kotlin-webpack/js/developmentExecutable/kotlin-js-long-as-bigint-cycle.js
```

**Actual (Webpack 5 dev bundle):**

```
TypeError: Cannot read properties of undefined (reading 'VOID3gxj6tk5isa35')
    at boxApply (kotlin-js-long-as-bigint-cycle.js:...)
    at createThis (kotlin-js-long-as-bigint-cycle.js:...)
    at $.new_kotlin_Unit_6sap86_k$ (kotlin-js-long-as-bigint-cycle.js:...)
    at ./kotlin/kotlin-kotlin-stdlib/kotlin/Unit.mjs
    at __webpack_require__
    at ./kotlin/kotlin-kotlin-stdlib/kotlin/ULong.mjs
    at __webpack_require__
    at ./kotlin/kotlin-kotlin-stdlib/kotlin/js/internal/longAsBigInt/longAsBigInt.mjs
    at __webpack_require__
    at ./kotlin/kotlin-kotlin-stdlib/kotlin/js/numberConversion.mjs
    at __webpack_require__
    at ./kotlin/kotlin-kotlin-stdlib/kotlin/js/bitUtils.mjs
    at __webpack_require__
    at ./kotlin/kotlin-kotlin-stdlib/kotlin/js/coreRuntime.mjs
```

## Cycles in generated stdlib `.mjs` files

Inspect `kotlin-js-long-as-bigint-cycle/build/compileSync/js/main/developmentExecutable/kotlin/kotlin-kotlin-stdlib/`:

1. **`longAsBigInt.mjs` <-> `ULong.mjs`**:
   - `kotlin/js/internal/longAsBigInt/longAsBigInt.mjs` imports `ULong$__init__impl__fjierw` from `../../../ULong.mjs` solely for
     `ulongFromUnsignedSafeDouble` (all other `ulong*` helpers in `longAsBigInt.mjs` operate on raw `Long`/`BigInt`).
   - `kotlin/ULong.mjs` imports 13 functions (`fromInt`, `add`, `subtract`, `multiply`, `ulongDivide`, `ulongRemainder`,
     `convertToByte`, `convertToShort`, `convertToInt`, `shiftLeft`, `shiftRightUnsigned`, `ulongToDouble`, `ulongToString`)
     from `./js/internal/longAsBigInt/longAsBigInt.mjs`.
   - Because low-level `bitUtils.mjs` and `numberConversion.mjs` import from `longAsBigInt.mjs`, this pulls `ULong.mjs` (and
     transitively `UByte.mjs`, `UShort.mjs`, `UInt.mjs`, `ULongRange.mjs`, `UnsignedJs.mjs`, `boxedLong.mjs`, and `Unit.mjs`)
     into `coreRuntime.mjs`'s module graph.
2. **`numberConversion.mjs` <-> `longAsBigInt.mjs`**:
   - `kotlin/js/numberConversion.mjs` imports `convertToInt` from `./internal/longAsBigInt/longAsBigInt.mjs`.
   - `kotlin/js/internal/longAsBigInt/longAsBigInt.mjs` imports `numberToChar` and `numberToDouble` from `../../numberConversion.mjs`.
3. **`ULong.mjs` <-> `boxedLong.mjs` (even in `es2020` BigInt mode)**:
   - `kotlin/ULong.mjs` still imports `get_ONE` from `./js/internal/boxedLong/boxedLong.mjs` (for `ULong.inc()` / `ULong.dec()`),
     while `boxedLong.mjs` imports `longAsBigInt.mjs` and `ULong.mjs` and runs eager top-level initialization
     (`ONE`, `MAX_VALUE`, `MIN_VALUE`, `ToStringTable`).
