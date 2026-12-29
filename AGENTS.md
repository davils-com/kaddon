# AGENTS.md

Binding rules for every agent and every person working in this repository. Kaddon is the addon system of Davils:
addons in the manner of Ktor with configurations, dependencies, interceptor pipelines, extension points, services,
events and health, installed when a host starts or loaded, unloaded and reloaded while it runs; and on the JVM,
addon archives loaded at runtime from bytes the application supplies, verified against its trust anchors and isolated
in a class space or in a process of their own. It is built on [Kore](https://github.com/davils-com/kore), logs through
the logging API of Kore (`kore-kheck`), reports through [kollect](https://github.com/davils-com/kollect) and
[konfetti](https://github.com/davils-com/konfetti), binds hosts to the shutdown and the failure handler of
[Knot](https://github.com/davils-com/knot), follows the rules of Kore and is published under the Apache License 2.0,
with security first. It is used in critical infrastructure.

## Repository

| Module | Artifact | Purpose |
|---|---|---|
| `kaddon-core` | `com.davils:kaddon-core` | `kaddon { }` and the `Host`, addons and their setup, the `AddonContext` and the `AddonLookup`, interceptor pipelines with phases, extension points, host services behind grants, health, the dynamic load, unload and reload of addons, the recovery of an addon after a failure, events, meters, spans and logging |
| `kaddon-manifest` | `com.davils:kaddon-manifest` | The manifest of a packaged addon, its strict JSON codec and the resolver of a consistent set of addons |
| `kaddon-archive` | `com.davils:kaddon-archive` | Reading an addon archive in memory within its limits, its digest and the verification of its signers against the trust anchors of the application, for the JVM |
| `kaddon-loader` | `com.davils:kaddon-loader` | Class spaces defined from memory, their visibility rules, the entry point of an archive, unloading and the detection of retained loaders, for the JVM |
| `kaddon-remote` | `com.davils:kaddon-remote` | The protocol between a server and an addon in another process: length-prefixed frames of canonical CBOR, messages, versions, limits, the sessions of a server and a client over any `Connection`, and channels |
| `kaddon-process` | - | A parent folder without a build file of its own, which groups the two process modules below |
| `kaddon-process/kaddon-process-server` | `com.davils:kaddon-process-server` | Addons in a process of their own, the side of the application: the client started through knot-process, the connection over the IPC of Konnect, the proxy addon, heartbeats, restarts through kontinuity-retry and the end of the process tree, for the JVM |
| `kaddon-process/kaddon-process-client` | `com.davils:kaddon-process-client` | The program of the client process that loads one archive into a host of its own and serves its channels, and its `ClientConfiguration`, for the JVM |
| `kaddon-testing` | `com.davils:kaddon-testing` | Test hosts, recorders and fake addons, and on the JVM archives built and signed in memory |
| `kaddon-bom` | `com.davils:kaddon-bom` | The bill of materials of every published module and of the `-jvm` artifact of the multiplatform ones for Maven, a Java platform built with `kaddon.bom`; `kaddonBomCheck` compares the POM with the modules |
| `build-logic` | - | One convention plugin per Kreate concern, composed by `kaddon.kotlin-library` and `kaddon.jvm-library` for the modules and `kaddon.root` for the root project; they hold nothing but `plugins { }` and `kreate { }` |

The root package of a module is `com.davils.kaddon.<module name without kaddon- and with dots>`, such as
`com.davils.kaddon.core` or `com.davils.kaddon.process.client`, and its Java module has the same name; the parent
folder of a nested module plays no part in it. A module with
public API declares it in `module-info.java` and exports only packages with public API; the runtime lives in an
`internal` package, which is never exported. The public packages are:

- `kaddon-core`: `com.davils.kaddon.core` with `.addon`, `.extension`, `.health`, `.pipeline` and `.service`
- `kaddon-manifest`: `com.davils.kaddon.manifest` with `.codec` and `.resolution`
- `kaddon-archive`: `com.davils.kaddon.archive` with `.verification`
- `kaddon-loader`: `com.davils.kaddon.loader` with `.space` and `.visibility`
- `kaddon-remote`: `com.davils.kaddon.remote` with `.channel`, `.message` and `.session`
- `kaddon-process-server`: `com.davils.kaddon.process.server`
- `kaddon-process-client`: `com.davils.kaddon.process.client` with `.channel`
- `kaddon-testing`: `com.davils.kaddon.testing`

Kaddon uses Kore wherever Kore has the building block: `ValidatingBuilder` and `@DavilsDsl`, validation and violation
codes, versions and their ranges, `SafeText`, `Outcome`, `immutableList()`, `isolated { }`, `attempted { }` and the
`Davils*` annotations; it parses JSON with the strict parser of krypt-jose and CBOR with the codec of krypt-cose,
verifies signatures and certificate paths with krypt-cms and krypt-x509, starts processes with knot-process, connects
server and client over the IPC of Konnect and backs off restarts with kontinuity-retry. Never write a second version of
something Kore or another library of Davils has.

**Kaddon never touches the filesystem.** It reads no file, lists no directory, stages nothing and writes no file or
standard stream. Every archive comes from an `ArchiveSource`, every setting from the application, every trust anchor,
command and address from an interface the application implements. A socket file that Konnect binds lives at the
address the application chose.

## Targets

`kaddon-core`, `kaddon-manifest`, `kaddon-remote` and `kaddon-testing` are Kotlin Multiplatform libraries with the
targets `jvm`, `wasmJs`, `linuxX64`, `macosArm64` and `mingwX64`, built with `kaddon.kotlin-library`. The Wasm tests
run under Node.js. Every host compiles the tests of all three native targets, but the tests of a native target run
only on a host of its operating system.

`kaddon-archive`, `kaddon-loader`, `kaddon-process-server` and `kaddon-process-client` load JVM bytecode and exist only
on the JVM. They are plain JVM libraries built with `kaddon.jvm-library`, with their code in `src/main/kotlin` and their
tests in `src/unitTest/kotlin` and `src/integrationTest/kotlin`.

`kaddon-bom` is a Java platform built with `kaddon.bom`. It constrains every published module and holds no code.

## Verify

```bash
./gradlew check
```

Nothing is done until it is green. `check` compiles with warnings as errors (Kotlin with progressive mode and
extra warnings, javac with `-Xlint:all -Werror`), runs Detekt with type resolution, the Kreate rule set and
`allRules`, the unit tests on the JVM, on Node.js and on the native target of the host, the integration tests on the
JVM, Kover verification, the API and semver check, the license header check, the changelog check, every Trivy scan
and the Kreate assurance gate, which blocks on every finding. The gate reads OSV.dev and deps.dev and Trivy downloads
its database, so `check` needs the network. The build runs on JDK 25; `gradle/gradle-daemon-jvm.properties` pins the
daemon to it and toolchains are never downloaded.

To build against local builds of the libraries of Davils, publish them with `./gradlew kreateLocalPublish` in their
repositories; local mode substitutes them until it is turned off with `-Pkreate.local=false`.

## Addon system

These rules keep the addon system fit for critical infrastructure. A change that breaks one of them is not merged.

- **An addon is a top-level value** made with `createAddon`, with a strict `AddonId` of at most
  `Limits.MAX_ID_LENGTH` characters. It is its own key: addons find each other through the addon value, or by id and
  the class of their instance for an addon loaded from an archive, never by a name alone.
- **Order comes from `requires` only.** `optional`, the lookup and the services never order anything. During
  `start { }` the lookup sees only the addons that started before; work that needs every addon goes into
  `started { }`.
- **The setup only declares.** It records dependencies, pipelines, interceptors, extension points, extensions,
  subscriptions, health checks, shutdown tasks and the start; it never reaches another addon, which fails the setup.
- **Every description is validated at once.** A new rule gets a violation code in `ViolationCodes` of its package, and a
  new limit goes into `Limits` of its module, never into a private constant.
- **Foreign code is contained.** Setups run in `isolated { }`, starts, stops, drains, interceptors, health checks and
  listeners in `attempted { }` under the timeouts of the host, and the logger behind an `isolated` check of its level.
  A failure in the scope of a running addon reaches the failure handler and `AddonEvent.Failed`, never the scope of
  the host. Only the addon itself leaves `AddonState.Failed` again, through `AddonContext.recovered()` of its current
  run, which publishes `AddonEvent.Recovered`; a failed start is final.
- **What an addon brings leaves with it.** Unloading drains the points it extends while everything it brought is still
  in place, then the pipelines it takes part in, stops it, withdraws its interceptors, extensions, subscriptions,
  services and shutdown tasks, cancels its scope and only then releases its origin, such as its class space. Nothing of
  an unloaded addon stays reachable from the host. Until the first stop a change can be refused or cancelled and undoes
  its drains; from then on it runs to its end.
- **No unchecked casts.** An instance, an extension or a service is checked against the class its addon, point or key
  recorded.
- **Nothing leaks.** `toString`, events and log records show ids, names, counts, states and the class of a cause,
  never a configuration value, a setting, the message of an exception or a secret.

## Isolation

- **A class space is not a sandbox.** It separates what an addon can see and link against; code in the same JVM can
  still use the reflection, threads, memory and native access the JVM gives it. The KDoc, README and SECURITY.md say so
  wherever isolation is offered, and code that cannot be trusted runs in `kaddon-process-server`.
- **Verification fails closed.** Loading an archive needs an `ArchiveVerifier`; there is no default that accepts
  every archive. `ArchiveVerifiers.unverified(reason)` is the only way around it, and every load through it emits
  `ArchiveEvent.VerificationDisabled` and a warning.
- **Visibility is declared.** A class space sees the JDK, the shared packages of the host, the exports of the addons it
  requires and its own classes, nothing else. A shared package never opens a package with a segment named `internal`
  below it; such a package is shared only by its full name. It never defines a class of `java.*`, `kotlin.*` or a
  package under a shared package and never loads a native library.
- **Never Java serialization.** Nothing crosses a process boundary but the messages of `kaddon-remote`: frames with a
  four-byte big-endian length that is checked against `Limits.MAX_FRAME_BYTES` before a byte is allocated, holding
  canonical CBOR that the strict decoder of `kaddon-remote` reads without throwing. A breach of the protocol closes
  the session or is dropped and counted as the `ViolationPolicy` says, never ignored.
- **The token and the address go only into the environment** of a client, never onto its command line; the token is
  fresh for every start, comes from `SecureEntropy` and is compared in constant time. The server listens for the current
  user only, unless the application allows another user through `access`, and accepts exactly one connection per
  start.
- **A client ends by returning from `main`**, never through `System.exit`, and the server ends the whole process tree
  of a client on unload, on a give-up and when the host is cancelled.

## Code rules

Enforced by Detekt with the Kreate rule set, the `libraries` rule set, `allRules` and warnings as errors, without
a baseline. Build scripts and `build-logic` follow the same rules, although Detekt does not analyse them.

- **License header first.** Every `.kt`, `.kts`, `.java`, `.properties` and YAML file starts with the Apache 2.0
  header, byte for byte as in the existing files; only the files Gradle generates in `gradle/` are exempt.
  `kreateLicenseHeaderCheck` and Detekt enforce it.
- **No comments.** No `//`, no `/* */` other than the license header. Names, types and tests carry the intent.
- **KDoc on public API only**, with `@param`, `@return`, `@throws` and `@since`, and never on internal or private
  declarations; protected members of public open or abstract classes are API and get KDoc. A new declaration gets
  the version it first ships in; existing `@since` values never change. KDoc states what a caller must know:
  behaviour on invalid input, the limits that apply, thread safety and every security consideration.
- **No `else`.** Return early; a `when` over a sealed type or an enum is exhaustive without `else ->`.
- **At most two chained calls.** Name intermediate results and computed conditions.
- **Named arguments** wherever a call passes two or more values of which the meaning is not obvious from the call.
- **One top-level type per file**, named after it; a file of functions is named after its role, such as
  `Hosts.kt`.
- **No package for a single file.** A subpackage holds at least two files. A file that would stand alone in a
  package lives in the parent package instead. Exceptions are the root package of a module and an `internal` package.
- **No `!!`, no `lateinit`.** Model absence as a type or return early.
- **Explicit API.** Everything is `internal` unless a consumer needs it. A type only Kaddon creates, such as a built host,
  has an `internal` constructor.
- **Names.** No type, file, function or property carries the name of the library or of kide as a prefix: `Container`,
  never `KaddonContainer` or `KideContainer`. The package says where a declaration comes from. The only prefix is
  `Davils` on the annotations of Kore. The ids of the Gradle plugins in `build-logic` keep their `kaddon.` prefix.
- **`@DavilsInternal`** API of Kore is used only through a local or file-level `@OptIn(DavilsInternal::class)`, and
  every such use is listed in the AGENTS.md of Kore, so that Kore keeps it stable.
- **Immutable values.** Public types are immutable; public collections are copied with `immutableList()`,
  `immutableSet()` or `immutableMap()` of Kore, never stored from `toList()` or `+`.
- **No public `data class`.** It freezes `copy` and `componentN` into the binary API. Write a regular class with
  `equals`, `hashCode` and `toString`; `value class` stays allowed.
- **Explicit return types** on public functions with an expression body or a result; a block body that returns
  nothing omits `: Unit`, which the compiler rejects as redundant.
- **Kotlin first**, Java only where Kotlin offers no equivalent, and only in `jvmMain`. Experimental Kotlin API is
  allowed only through a local `@OptIn` and never appears in a public signature.
- **Nothing global.** No mutable singletons, no static configuration, no threads or timers of the library's own.
  An application holds its `Host` and passes it on. Detekt does not enforce this rule; reviews do.

## Security rules

Everything an addon, an archive, a manifest, a setting or a peer process brings may be hostile or broken. Kaddon is
built so that a mistake fails closed.

- **Limits before work.** Ids, names, manifests, archives, frames and the numbers of addons, interceptors, extensions
  and calls are bounded by the `Limits` of their module before the work grows with them.
- **Escape untrusted text exactly once, at the sink.** A refused id, name or entry is shown through `SafeText` of Kore.
- **No side effects of its own.** What Kaddon reports goes to the `Logger`, the meter registry, the tracer and the
  event bus the application configures.
- **Logging through kore-kheck only.** A module logs to the `Logger` of its configuration, `Logger.None` by default,
  and never depends on an implementation such as kheck, not even in tests. One internal class per module calls the
  logger, behind a check of the level inside `isolated { }`, so a disabled level builds no record. Messages are
  constant sentences; a record names ids, names, states and counts, never a value.
- **Secure randomness only.** No `java.util.Random`, `kotlin.random.Random` or `ThreadLocalRandom`; the tokens of the
  process module come from `SecureEntropy` of Kore.

## Tests

- Kotest `FunSpec` only, Kotest assertions only, no mocking library; fakes live in a `fixture` package next to the
  tests that use them, or in `kaddon-testing` when users need them too.
- One `context` per behaviour or function; test names read as sentences. No mutable variable in a spec lambda
  (KT-90674); state lives in fixtures.
- Tests of a multiplatform module live in `src/commonUnitTest/kotlin` and run on the JVM, on Wasm and on the native
  target of the host. A test that needs the JVM lives in `src/jvmUnitTest/kotlin`. Tests that start a process live
  in `src/integrationTest/kotlin`. `src/test` is rejected by the build.
- The unit tests of `kaddon-process-server` run the client as a script on a fake `ProcessLauncher` and an in-memory
  `Connection`, in the virtual time of Kotest. Its integration tests are the only tests that start processes: they
  start real client JVMs from the test class path through knot-process, at a fresh address of Konnect and with an
  archive that `TestArchives` signed in memory, and check calls, notifications, restarts, wrong tokens and digests,
  oversize frames and the end of the process tree.
- Property tests with adversarial generators for every parser, every codec and every security invariant.
- Every change ships with its tests; a fixed weakness ships with a test that would have caught it.

## Build

- Every module applies exactly one plugin, `kaddon.kotlin-library`, `kaddon.jvm-library` or, for `kaddon-bom`,
  `kaddon.bom`, and declares nothing but its description and its dependencies. `kaddon-testing`, and for the client the
  IPC server of Konnect, are added to the test suites through the configurations that Kreate creates late. Detekt, Kover, Kotest, Trivy, the compiler and
  publishing are configured only in `build-logic`, through Kreate.
- `build-logic` holds no Kotlin classes, no tasks of its own and no Gradle API calls beyond reading the version
  catalog, the substitution of `org.lz4:lz4-java` by `at.yawk.lz4:lz4-java` on the classpaths of Detekt and the
  8 MiB of stack the test binary of `mingwX64` reserves, and `BomCheck`, the task behind `kaddonBomCheck`. Anything
  else Kreate cannot express yet is added to Kreate, never programmed here.
- Every plugin in `build-logic` configures one Kreate concern and applies `kaddon.base`: `kaddon.dependency-locking`,
  `kaddon.git-hooks`, `kaddon.trivy`, `kaddon.assurance`, `kaddon.platform`, `kaddon.web-tools`, `kaddon.testing`,
  `kaddon.detekt`, `kaddon.coverage`, `kaddon.api-validation`, `kaddon.docs`, `kaddon.publish`, `kaddon.archives`,
  `kaddon.tool-classpaths`, `kaddon.changelog`, `kaddon.license-header`, `kaddon.standards` and `kaddon.bom`. A new
  concern gets a plugin of its own, never a block in a composing plugin.
- Dependencies are declared in `gradle/libs.versions.toml`, grouped and commented as in Kore. Libraries of JetBrains
  and of Davils may be added when they are needed; every other dependency needs the approval of a maintainer.
  kontinuity is a direct dependency where it is used, never an optional module.
- Only `repo.davils.com` serves `com.davils` and its subgroups, through `exclusiveContent`. Everything else comes from
  Maven Central, except the Gradle plugins only the Gradle Plugin Portal has, and Node.js and Yarn from `nodejs.org`
  and the GitHub releases of Yarn. Nothing is ever resolved from `mavenLocal()`.
- After a dependency changes, refresh the locks and the verification metadata and review what changed:

  ```bash
  ./gradlew -Pkreate.local=false kreateResolveAndLockAll :build-logic:dependencies --write-locks --write-verification-metadata pgp,sha256 --export-keys --no-configuration-cache
  ```

- Kaddon builds only with released versions of Kreate and of the Davils libraries it uses.
  `gradle/verification-metadata.xml` trusts `com.davils` artifacts only by the signature of the Davils release key
  `36F578E8AD2D4391E0FA6C18154C625FAD370063`; the one exception is the exact trust rule of Kreate for
  `-local-SNAPSHOT` builds, which the pipeline removes before every CI build.
- A finding of the assurance gate that is a known, harmless property of a dependency gets an `ignore` rule in
  `kaddon.assurance`, with a reason, the exact module and an expiry date no more than six months ahead. CRITICAL and
  HIGH findings can never be ignored.

## Public API

The `api/*.api` dumps are the contract. `kreateApiCheck` fails on every unrecorded change and
`kreateApiSemverCheck` on a version that does not match it. A deliberate change is recorded with
`./gradlew kreateApiDump` and gets a `CHANGELOG.md` entry. A breaking change needs a major version and a commit
marked as breaking. Deprecate before removing: `@Deprecated` with a `ReplaceWith`, for at least one minor release.
The values of the violation codes and the names of meters, spans and topics never change once released.

## Releases

The version lives in `gradle.properties` and nowhere else; `kreateReleaseGuard`, which runs before every
publication, refuses a build whose resolved version differs from it, so no environment variable can change what is
published. Every build without a release tag is a `-SNAPSHOT`. A release is a tag without a `v`, such as `1.0.0`,
that equals that version, sits on a commit of `main` and is built without any snapshot tooling; the guard refuses
every other combination before anything is published. Snapshots go to `https://repo.davils.com/snapshots`, releases
to `https://repo.davils.com/releases`, and never to Maven Central. The pipeline publishes with
`publishAllPublicationsToDavilsRepository` and `--no-configuration-cache`, with the credentials in
`DAVILS_MAVEN_NAME` and `DAVILS_MAVEN_SECRET`, as kotlin-workflow hands them to Gradle, and the signing key in
`ORG_GRADLE_PROJECT_signingInMemoryKey`, `…KeyId` and `…KeyPassword`; a release without a signing key fails. A
release of Kaddon needs a released Kore.

## Git

Work on `develop`, release from `main`. Conventional Commits in English with the module as scope, such as
`feat(core): ...` or `fix(loader): ...`. Small commits, one concern each. Commit only when asked. No
`Co-Authored-By` trailer and no other attribution to tools or AI assistants.
