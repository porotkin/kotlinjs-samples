# K/JS: `_init_properties_*` and `$static_init` emit `return Unit$getInstance()` / `return Unit$instance` instead of `return;`

In Kotlin `2.5.0`, synthesized lazy-property initializers (`_init_properties_*`) and static initializers
(`$static_init`) emit `return Unit$getInstance();` (development) or `return Unit$instance;` (production) on their
already-initialized early-return path, even though their return value is never used and the normal initialization path
falls off the end and returns `undefined`.

## Steps to reproduce

```bash
./gradlew :kotlin-js-init-returns-unit:jsDevelopmentExecutableCompileSync :kotlin-js-init-returns-unit:jsProductionExecutableCompileSync
```

Inspect:
- `kotlin-js-init-returns-unit/build/compileSync/js/main/developmentExecutable/kotlin/kotlinjs-samples-kotlin-js-init-returns-unit/main.mjs`
- `kotlin-js-init-returns-unit/build/compileSync/js/main/productionExecutable/kotlin/kotlinjs-samples-kotlin-js-init-returns-unit/main.mjs`

## Actual generated JS (development)

```js
import { Unit$getInstanceu5z48rdn3d6z as Unit$getInstance } from '../kotlin-kotlin-stdlib/kotlin/Unit.mjs';
...
function WithCompanion$static_init() {
  var state = WithCompanion$static_init_state;
  if (!state)
    return Unit$getInstance();
  ...
}
function ValueWithCompanion$static_init() {
  var state = ValueWithCompanion$static_init_state;
  if (!state)
    return Unit$getInstance();
  ...
}
function _init_properties_main_kt__ykjpl3() {
  var state = properties_initialized_main_kt_ask6ij;
  if (!state)
    return Unit$getInstance();
  ...
}
```

In production, `return Unit$getInstance();` becomes `return Unit$instance;`, still requiring an import from `Unit.mjs`.
The same also happens for explicit early `return` statements in regular `Unit`-returning functions (`normalEarlyReturn`).

## Expected

`if (!state) return;` with no `Unit.mjs` import needed for `_init_properties_*` or `$static_init`.

## Impact

- Every `.mjs` file in `per-file` mode that has lazy top-level properties or a static initializer unnecessarily imports `Unit.mjs`.
- In `kotlin-stdlib`, this spurious `Unit.mjs` import closes the circular dependency chains from `Primitives.mjs` (`Long$static_init`),
  `bitUtils.mjs` (`_init_properties_bitUtils_kt__nfcg4k`), `ULong.mjs` (`ULong$static_init`), and `UShort.mjs` (`UShort$static_init`)
  back into `Unit.mjs` -> `coreRuntime.mjs`.
- Adds an unnecessary `Unit$getInstance()` call on every already-initialized hot-path check in development builds.
