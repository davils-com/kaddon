# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 1.2.0 - 2026-12-29

### Added

- **Draining an extension point before extensions leave it.** `AddonSetup.declare(point, drain, resume)` declares a
  point whose addon lets go of extensions before an unload, a reload or a failed load takes them away, such as a server
  that refuses new calls of the routes of an addon and finishes the running ones. `drain` runs once per point and
  change with all extensions that leave, while the leaving addons still run with everything they brought, and the
  change waits for it. `resume` gets the same extensions when they stay, because the change ended with
  `UnloadFailure.Busy` or its caller was cancelled before the first addon stopped. Both run contained, within the origin
  of the addon that declares the point and each within `Timeouts.drain`. A drain that fails or runs out of time is
  logged and named in the new `UnloadReport.undrained`, which `UnloadReport.isClean` takes into account, and the addon
  is unloaded anyway. A stop of the host drains no point; that is what the drain phase of the shutdown is for.
- **A manifest at a path of the application.** `ArchiveReaderBuilder.manifest` names the entry that holds the manifest of
  an archive, `Manifests.PATH` by default, so an application with a `ManifestCodec` of its own keeps its manifest in its
  own file, such as `META-INF/acme/plugin.yaml`. A name no archive can hold, a nested archive and the files of the signed
  JAR format, which no signature covers, are refused with `ViolationCodes.INVALID_MANIFEST`. The constructor of
  `ManifestFailure.Malformed` is public, so such a codec reports what it refuses.

### Changed

- **Kaddon builds on Kore 3.5.0, konfetti 2.1.2, kollect 3.1.0, kontinuity 3.1.0, Konnect 2.3.0, Knot 4.0.1, krypt 2.1.1,
  Kreate 5.12.2 and the pipeline of kotlin-workflow 2.2.0.**
- A build of main and a release no longer wait for a macOS runner, and every target is published from Linux. develop still tests on macOS when a runner is free.

### Fixed

- **A cancelled unload or reload no longer leaves an addon half unloaded.** When the caller was cancelled while an
  unload waited for running executions, the interceptors of the addon stayed out of their pipelines although it kept
  running; they now take part again. A cancellation after the first addon began to stop left it stopping forever, with
  its extensions still visible and its origin never released, and a cancelled reload lost the old addon; from that
  moment on the change now runs to its end, within the timeouts of the host.
- **`kaddon-bom` manages the `-jvm` artifact of every multiplatform module**, such as `com.davils:kaddon-core-jvm`, so a Maven build that
  imports it needs no version of its own for them.

## 1.1.0 - 2026-12-21

### Added

- **Concluding the start of a host.** `AddonContext.conclude(reason)` lets an addon end the start of its host from its
  own start without failing it, such as a second instance of an application that handed its arguments, files and URIs
  to the running one over IPC. The start of the addon counts as successful, no later addon starts, the work after the
  start runs for no addon, every addon that started is stopped again in the reverse order and its origin released,
  and `Host.start()` returns `HostOutcome.Concluded(addon, reason)` with the host `HostState.Stopped`. The host
  publishes `HostEvent.Concluded`, marks the start span of the addon with `kaddon.concluded` and `kaddon.reason` and
  logs the addon and the reason, never a value. The reason is a dotted lower-case code of at most
  `Limits.MAX_NAME_LENGTH` characters. A call outside the start of an addon while its host starts, during a load into
  a running host, a second call and an invalid reason throw a `ValidationException` with
  `ViolationCodes.CONCLUDE_OUTSIDE_START`, `ViolationCodes.ALREADY_CONCLUDED` or `ViolationCodes.INVALID_REASON`, so
  an ignored refusal fails the start instead of letting the host run on. A start that fails or runs out of time after
  the conclusion still fails the host. `Host.run()` shuts a concluded host down at once and returns the report.
- **`concludingAddon` in `kaddon-testing`**, a recording addon that concludes the start of its host.

### Changed

- **`Host.start()` returns `Outcome<HostOutcome, StartFailure>`** instead of `Outcome<Unit, StartFailure>`, so a caller
  tells `HostOutcome.Running` apart from `HostOutcome.Concluded`. The JVM and klib signatures are unchanged; code that
  names the old type of the outcome or compares the success with `Unit` needs to be updated.

## 1.0.0 - 2026-12-17

### Added

- **The build of Kaddon.** Kreate 5.12.0 on Gradle 9.9.4 and Kotlin 2.5.0, with strict locking and verification,
  Detekt with every rule, the API check, Trivy, the standards audit and the assurance gate.
- **Hosts and addons in `kaddon-core`.** `kaddon { }` describes a host and validates it at once: addons made with
  `createAddon`, with strict ids, configurations, `requires` and `optional` dependencies, settings, services behind
  capabilities and a grant policy that denies by default, timeouts and limits. A host starts its addons in the order
  of their dependencies, contains their setups, starts, stops, interceptors, health checks and listeners, gives each
  a scope of its own whose failures reach the failure handler, and stops them through the shutdown of Knot. An addon
  that failed while it ran and repaired what failed returns to running through `AddonContext.recovered()`, which
  publishes `AddonEvent.Recovered` and lets the health of the host recover with it; a failed start stays final.
- **Extension points and interceptor pipelines.** Addons declare points with a cardinality and keys and extend them,
  with a live view of the extensions, and declare pipelines in the manner of Ktor, with phases, `proceed`,
  `proceedWith` and `finish`, a failure policy, a bounded depth and leases that let an unload wait for running
  executions.
- **Load, unload and reload while a host runs.** Addons are loaded with the checks of a built host, unloaded with a
  refusing or cascading policy after their executions drained, and reloaded with a rollback to the old addon; what an
  addon brings leaves with it and its origin is released exactly once.
- **Health, events, meters, spans and logs.** `Host.health()` runs the health checks of the addons; the host publishes
  events of hosts, addons, extensions, pipelines and services, measures through kollect, traces the start of addons
  and the execution of pipelines and logs through kore-kheck, showing ids, names, counts and states, never a value.
- **Manifests and their resolution in `kaddon-manifest`.** `addonManifest { }` describes the manifest of a packaged
  addon at `META-INF/kaddon/addon.json` and validates every part at once: id, version, texts, vendor, license, the
  ranges of host and API, the entry point, dependencies, exported packages, capabilities and isolation.
  `JsonManifestCodec` reads it with the strict and bounded JSON parser of krypt-jose, refuses unknown, duplicate,
  missing and mistyped members, and writes canonical JSON. `DefaultResolver` selects the highest version of every addon
  that fits the host, the API and every other addon, refuses duplicates, missing and incompatible dependencies and
  cycles, cascades every refusal to the dependents and orders the selection by `requires`.
- **Addon archives in `kaddon-archive`.** On the JVM, `archiveReader { }` reads an archive from an `ArchiveSource`
  in memory, never from the filesystem: it parses the local headers once, counts every inflated byte against the
  limits of the archive, of an entry, of all entries and of the compression ratio, and refuses encrypted entries,
  names that are no safe relative path, duplicates and names that collide once case and Unicode are folded, nested
  archives and an archive without a valid manifest. `SignedArchiveVerifier` accepts a signed JAR only if krypt
  verifies every signature block under the policy of the application, the JDK finds no changed entry, every entry a
  signature names is present, every entry is signed by the same signers and each of them leads to a trust anchor at
  the time of the clock, valid for code signing and not revoked. `DigestPinning`, `ArchiveVerifiers.allOf` and
  `anyOf` combine verifiers, and `ArchiveVerifiers.unverified` is the only way around verification, which publishes
  an event and warns on every use.
- **Class spaces in `kaddon-loader`.** On the JVM, `archiveLoader(host) { }` reads an archive with an `ArchiveReader`,
  verifies it with the `ArchiveVerifier` it requires, checks the ranges of API and host, finds the running addons it
  requires, defines its classes in a `ClassSpace` of its own from memory and starts the addon its entry point gives in
  the host. A class space delegates nothing to a parent: it sees the exported packages of the platform modules without
  the internals of the JDK, the shared packages of the host, the packages its dependencies export and its own classes;
  it never defines a class of `java`, `javax`, `kotlin`, a shared package or a package of a dependency, never loads a
  native library and serves its resources from memory under `kaddon:` URLs. Denied classes are published, counted and
  logged by name only. `SpaceOrigin` sets the context class loader around the code of the addon and, once released,
  closes the space and watches it until it becomes unreachable, reporting a space that is retained after the release
  timeout. Every refusal is a typed `ArchiveLoadFailure`. A loader refuses an archive that asks for a process of its own
  unless its `isolation` says it runs inside one, as the client of `kaddon-process-client` does. A class space separates
  what an addon can see and link against; it is not a sandbox. `Host.scope` and `Host.timeSource` hand out the scope and
  the time source of a host for such tools.
- **The wire between a server and an addon process in `kaddon-remote`.** Messages travel as frames with a four-byte
  big-endian length whose limit is checked before a byte is allocated, encoded as canonical CBOR with the strict and
  bounded codec of krypt-cose and read by a hand-written decoder that refuses unknown, duplicate, missing and
  mistyped keys, every non-canonical encoding and every value beyond `Limits` with a typed `ProtocolFailure` and never
  throws. `serverSession` and `clientSession` run over any `Connection`: a handshake with the version of the protocol
  and a token compared in constant time, the archive in parts checked against its SHA-256 digest, settings, start,
  stop, health checks, calls on typed `RemoteChannel`s with correlation, in-flight limits and timeouts on the clock
  of the host, typed notifications on `NotificationChannel`s with a bounded buffer that drops or closes, and log
  records with a rate limit. Every violation closes the session or is dropped and counted by its `ViolationPolicy`,
  and the sessions publish events on `kaddon.remote`, measure through kollect and log through kore-kheck, showing
  types, ids, counts and states, never a token, a payload or a setting.
- **Addons in a process of their own in `kaddon-process-server`.** On the JVM, `processIsolation(host) { }` reads and
  verifies an archive in the host, starts the client through the `ProcessLauncher` of knot-process with the `Command` of
  the application, hands it a fresh token of 32 bytes and the IPC address only in its environment, accepts exactly one
  connection of the current user on that address, and runs the handshake, the archive, the settings and the start within
  their timeouts. The addon joins the host as a proxy, and `RemoteAddon` calls its `RemoteChannel`s and receives its
  notifications. A watchdog of heartbeats, the session and the process turns a lost child into `AddonEvent.Failed` and
  asks the `RestartPolicy`, by default an exponential backoff through kontinuity-retry with a limit of restarts, each
  with a new token, before it gives the addon up. A restart that succeeds recovers the proxy addon through
  `AddonContext.recovered()`, so the host counts it as running and healthy again. Stopping sends a goodbye, waits the
  stop timeout and ends the process tree, also when the host is cancelled. The standard streams of the child are drained
  and only counted; its log records reach the logger of the host as constant messages with bounded text. `ProcessEvent`s
  on `kaddon.process.server` report starts, losses and give-ups.
- **The client in `kaddon-process-client`.** On the JVM, `Client.main` reads its token and address from the environment,
  connects, proves the token, receives the archive and checks its digest again, verifies and loads it with the
  `ArchiveVerifier` of a `ClientConfiguration` found through the `ServiceLoader` into a small host of its own, serves
  the channels the addon extends on `ClientChannels.SERVED` and `ClientChannels.PUBLISHED`, answers health checks,
  forwards its logs and ends by returning from `main`, never through `System.exit`. Without a configuration it pins the
  digest the server sent.
- **The bill of materials in `kaddon-bom`.** `com.davils:kaddon-bom` constrains every module of Kaddon to one
  version, so an application imports it once as a platform and declares the modules without versions.
- **Test support in `kaddon-testing`.** `testHost` creates a host with a fixed identity; `RecordingLogger`,
  `RecordingTracer`, `recorderOf` and `MapSettings` record what a host logs, traces and publishes and hand it
  settings; `recordingAddon` records the setup, start and stop of addons in a `LifecycleRecorder`; `TestManifests`
  describes manifests with defaults. On the JVM, `TestArchives` builds addon archives in memory and signs them in the
  signed JAR format with a trusted, an expired or an untrusted test signer, also partly or with a tampered entry,
  and rearranges them for hostile tests: raw archives with any names, an entry before the manifest, an entry removed
  and an entry marked as encrypted.

### Security

- **Shared packages refuse their `internal` packages in `kaddon-loader`.** A class space no longer sees a package
  with a segment named `internal` below a shared package, such as `com.davils.kaddon.core.internal`; such a package
  routes to `Route.Denied` and is shared only by its full name. `SharedPackages.DEFAULTS` name the `internal`
  packages that compiled Kotlin code and the inline functions of the standard library and the coroutines link
  against. An archive still cannot define a class in any package under a shared package.

### Changed

- **Restarts in a row in `kaddon-process-server`.** `RestartPolicy.backoff` takes a `stableAfter`, ten minutes by
  default and bounded by `Limits.MIN_STABLE_AFTER` and `Limits.MAX_STABLE_AFTER` with
  `ViolationCodes.INVALID_STABLE_PERIOD`. A restarted process that runs for that long ends the row of restarts, so its
  loss is restarted at once and counted from zero again; a client that the timeout of its command ends is no longer
  given up after a number of such ends.
