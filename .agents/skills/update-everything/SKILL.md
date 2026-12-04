---
name: update-everything
description: Use when asked to "update everything", bump dependencies, upgrade Kotlin, kotlin-wrappers, Compose, AGP, Ktor, Node, webpack, the Gradle wrapper, GitHub Actions, or refresh package-lock.json files anywhere in kotlinjs-samples, including the included builds kmp-mvvm and gradle-structure-test.
---

# Update everything

Bump every pinned version in the repo to its latest **stable** release, regenerate what is generated, and prove every build still works. The repo is several Gradle builds, not one: the root build `includeBuild`s the others, but root `./gradlew build` (what CI runs) does not build them.

## Where versions live

| File | What |
|---|---|
| `gradle/libs.versions.toml` | root build and `build-logic` (reads it via `files("../gradle/libs.versions.toml")`); `kotlin-wrappers` also feeds the `kotlinWrappers` catalog in `settings.gradle.kts` |
| `kmp-mvvm/gradle/libs.versions.toml` | standalone KMP build (AGP, Compose Multiplatform, androidx, kotlin-wrappers) |
| `gradle-structure-test/composite-builds/gradle/libs.versions.toml` and `gradle-structure-test/isolated-projects/gradle/libs.versions.toml` | benchmark twins: keep both files identical |
| `gradle-structure-test/*/build-logic/build.gradle.kts` | KGP and AGP **hardcoded** as plugin-marker coordinates, outside the catalogs; a mismatch fails with "Using multiple versions of the Android Gradle plugin" |
| `build-logic/src/main/kotlin/kotlin-tools-conventions.gradle.kts` | Node.js: `the<NodeJsEnvSpec>().version.set(...)` |
| `kmp-mvvm/build.gradle.kts` | `the<NpmExtension>().override("webpack", ...)` |
| `build.gradle.kts`, `gradle-structure-test/composite-builds/build.gradle.kts`, `gradle-structure-test/isolated-projects/build.gradle.kts` | `tasks.wrapper { gradleVersion = ... }` |
| every `gradle/wrapper/gradle-wrapper.properties` (7 builds: `git ls-files '*gradle-wrapper.properties'`) | Gradle wrapper |
| `.github/workflows/*.yml` | action majors (`actions/checkout`, `actions/setup-java`, `karakum-team/vitalik`) |
| `.kotlin-locks/js`, `.kotlin-locks/wasmjs`, `kmp-mvvm/kotlin-js-store` `package-lock.json` | generated; never hand-edit |

Keep one Kotlin version across all builds. Leave `minSdk`, `targetSdk`, `JvmTarget`, and `kmp-mvvm/gradle/gradle-daemon-jvm.properties` alone unless the user asks: those are policy choices, not dependency updates. `compileSdk` is different: it follows what dependencies require (see step 5).

## 1. Look up latest stable versions

`maven-metadata.xml` is **not** ordered by version (seskar lists `4.66.0` before `4.7.0`), so never take its last entry. Sort with `sort -V` and drop pre-releases:

```bash
stable() { grep -oE '<version>[^<]+</version>' | sed -E 's/<\/?version>//g' | grep -viE 'alpha|beta|rc|dev|eap|snapshot|-M[0-9]|pre' | sort -V | tail -1; }
mc() { echo "$1:$2 $(curl -s "https://repo1.maven.org/maven2/$(echo $1 | tr . /)/$2/maven-metadata.xml" | stable)"; }
gm() { echo "$1:$2 $(curl -s "https://dl.google.com/android/maven2/$(echo $1 | tr . /)/$2/maven-metadata.xml" | stable)"; }
pp() { echo "$1 $(curl -s "https://plugins.gradle.org/m2/$(echo $1 | tr . /)/$1.gradle.plugin/maven-metadata.xml" | stable)"; }

mc org.jetbrains.kotlin kotlin-gradle-plugin
mc org.jetbrains.kotlinx kotlinx-coroutines-core
mc org.jetbrains.kotlinx kotlinx-serialization-core
mc org.jetbrains.kotlin-wrappers kotlin-wrappers-bom
mc org.jetbrains.compose.runtime runtime
mc org.jetbrains.compose.material3 material3
mc org.jetbrains.androidx.lifecycle lifecycle-runtime-compose
mc io.ktor ktor-client-logging
mc org.slf4j slf4j-api
mc junit junit
pp io.github.turansky.kfc.application
pp io.github.turansky.seskar
gm com.android.tools.build gradle
gm androidx.activity activity-compose
gm androidx.appcompat appcompat
gm androidx.core core-ktx
gm androidx.test.espresso espresso-core
gm androidx.test.ext junit
curl -s https://services.gradle.org/versions/current | grep '"version"'
curl -s https://nodejs.org/dist/index.json | python3 -c 'import json,sys; print(next(x["version"] for x in json.load(sys.stdin) if "-" not in x["version"]))'
curl -s https://registry.npmjs.org/webpack/latest | python3 -c 'import json,sys; print(json.load(sys.stdin)["version"])'
for a in actions/checkout actions/setup-java karakum-team/vitalik; do echo "$a $(gh api repos/$a/tags -q '.[].name' | sort -V | tail -1)"; done
```

AGP and androidx live on Google Maven (`gm`), not Maven Central. A catalog entry already on a pre-release (e.g. `material3 = "1.12.0-alpha03"`) moves to the newest stable once one exists.

## 2. Bump the version files

Edit the TOML and `.kts` entries from the table above. Don't edit the generated `gradle/projects.versions.toml`. Then catch stragglers the table misses: for every old version you replaced, `git grep -nF '<old version>' -- '*.kts' '*.toml' '*.properties'` must come back empty, apart from comments and READMEs that describe a bug on that version.

## 3. Upgrade the Gradle wrapper in all 7 builds

Edit the three `tasks.wrapper { gradleVersion = ... }` lines first, then follow the `gradle-skills:gradle-wrapper-upgrade` skill **in each of the 7 build roots**: root, `kmp-mvvm`, `gradle-structure-test/composite-builds` and its `mobile`, `server`, `web`, plus `gradle-structure-test/isolated-projects`. One `-bin.zip.sha256` checksum serves all of them; run `:wrapper` twice per build.

## 4. Regenerate npm lockfiles

```bash
./gradlew kotlinUpgradePackageLock kotlinWasmUpgradePackageLock
(cd kmp-mvvm && ./gradlew kotlinUpgradePackageLock)
(cd gradle-structure-test/isolated-projects && ./gradlew kotlinUpgradeYarnLock)
(cd gradle-structure-test/composite-builds && ./gradlew :common:kotlinUpgradeYarnLock)
(cd gradle-structure-test/composite-builds/web && ./gradlew kotlinUpgradeYarnLock)
```

`composite-builds/common` has no wrapper of its own; reach it through the composite root as `:common:...`.

Without this, a kotlin-wrappers, Kotlin, or Node bump fails the build with "Lock file was changed". The `gradle-structure-test` yarn locks are gitignored, so they produce no diff but still fail local builds. The `vitalik` workflow also refreshes the tracked npm locks after pushes to `main`, but local builds need them now.

## 5. Verify every build

```bash
./gradlew build
for b in kmp-mvvm gradle-structure-test/composite-builds gradle-structure-test/isolated-projects; do (cd "$b" && ./gradlew --console=plain build; echo "build $? $b"); done
```

Trust exit codes. Known failures and their fixes:

| Symptom | Cause | Fix |
|---|---|---|
| `checkDebugAarMetadata`: "requires ... compile against version 37.1 or later" | a newer androidx/Compose needs a newer (minor) compileSdk | raise compileSdk to the newest stable platform; for a minor level use `compileSdk { version = release(37) { minorApiLevel = 2 } }` (works in both `android {}` and the KMP `kotlin { android {} }` target; `kmp-mvvm` reads `android-compileSdk` and `android-compileSdkMinor` from its catalog) |
| `PlatformAttrTransform` or R8 failure on `platforms/android-NN/android.jar` | AGP auto-installed the platform while several modules raced on it; the directory exists without `android.jar` | `sdkmanager --uninstall "platforms;android-NN"`, then `sdkmanager --install "platforms;android-NN"` (`sdk.dir` is in `local.properties`), rebuild |
| "Using multiple versions of the Android Gradle plugin" | gst `build-logic/build.gradle.kts` still pins the old AGP/KGP | bump those literals |
| "Lock file was changed" | step 4 skipped for that build | run that build's upgrade-lock task |

Anything else red: bisect the bump that caused it (usually Kotlin, AGP, or Compose), hold that one version back, and report it rather than rewriting sources to force it through.

## 6. Report, don't commit

List old → new per version, anything held back and why. Commit only when asked; the history uses one commit per bump, titled like ``Kotlin `2.5.0` `` or ``Gradle `9.9.3` ``.
