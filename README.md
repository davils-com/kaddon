# Kaddon

Kaddon is the addon system of Davils for Kotlin on the JVM, on WebAssembly (`wasmJs`) and on Kotlin/Native. A host
runs addons in the manner of Ktor: each addon has a strict id, a validated configuration, dependencies, interceptor
pipelines with phases, extension points, host services behind grants, events and health. Addons are installed when a
host starts or loaded, unloaded and reloaded while it runs. On the JVM, Kaddon also loads addon archives at runtime
from bytes the application supplies, verifies them against the trust anchors of the application and runs each in a
class space of its own or in a process of its own.

Kaddon is built for hosts in critical infrastructure. It reads nothing from the filesystem and writes nothing to it:
every archive, trust anchor, setting, command and address comes from an interface the application implements. It logs
only to the logger of the logging API of [Kore](https://github.com/davils-com/kore) that the application sets,
reports through [kollect](https://github.com/davils-com/kollect) and [konfetti](https://github.com/davils-com/konfetti),
binds hosts to the shutdown and the failure handler of [Knot](https://github.com/davils-com/knot), is built on Kore and
is published under the [Apache License 2.0](LICENSE).

| Module | Artifact | Targets | What it holds |
|---|---|---|---|
| `kaddon-core` | `com.davils:kaddon-core` | all | `kaddon { }` and the `Host`, `createAddon`, the `AddonContext` and the `AddonLookup`, interceptor pipelines with phases, extension points, host services behind grants, health, the load, unload and reload of addons, recovery after a failure, events, meters, spans and logging |
| `kaddon-manifest` | `com.davils:kaddon-manifest` | all | `addonManifest { }`, the strict JSON codec of the manifest of an archive and the resolver of a consistent set of addons |
| `kaddon-archive` | `com.davils:kaddon-archive` | JVM | `archiveReader { }`, which reads an archive in memory within its limits, its digest and the verifiers: `SignedArchiveVerifier`, `DigestPinning`, `ArchiveVerifiers` |
| `kaddon-loader` | `com.davils:kaddon-loader` | JVM | `archiveLoader(host) { }`: class spaces defined from memory, their visibility rules, the entry point of an archive, unloading and the detection of retained class spaces |
| `kaddon-remote` | `com.davils:kaddon-remote` | all | The protocol between a server and an addon in another process: length-prefixed frames of canonical CBOR, messages, versions, limits, `serverSession` and `clientSession`, `RemoteChannel` and `NotificationChannel` |
| `kaddon-process/kaddon-process-server` | `com.davils:kaddon-process-server` | JVM | `processIsolation(host) { }`: the client started through Knot, the connection over the IPC of [Konnect](https://github.com/davils-com/konnect), the proxy addon, heartbeats, restarts and the end of the process tree |
| `kaddon-process/kaddon-process-client` | `com.davils:kaddon-process-client` | JVM | The program of the client process that loads one archive and serves its channels, and `ClientConfiguration` |
| `kaddon-testing` | `com.davils:kaddon-testing` | all | `testHost`, recording loggers, tracers and event recorders, recording addons, test manifests and, on the JVM, `TestArchives`, which builds and signs archives in memory |
| `kaddon-bom` | `com.davils:kaddon-bom` | - | The bill of materials of every module |

"All" targets are `jvm`, `wasmJs`, `linuxX64`, `macosArm64` and `mingwX64`. The JVM modules exist only on the JVM,
because they load JVM bytecode. Kaddon is written for Kotlin 2.5 or newer. On the JVM it requires JDK 25, and every
module is a named Java module named after its root package, such as `com.davils.kaddon.core` or
`com.davils.kaddon.process.client`.

## Installation

Kaddon is published to the Davils repository, not to Maven Central. Declare it for the `com.davils` group only:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven("https://repo.davils.com/releases") }
            filter { includeGroupAndSubgroups("com.davils") }
        }
        mavenCentral()
    }
}
```

```kotlin
// build.gradle.kts
dependencies {
    implementation(platform("com.davils:kaddon-bom:1.2.0"))
    implementation("com.davils:kaddon-core")
    implementation("com.davils:kaddon-loader")
    implementation("com.davils:kaddon-process-server")
    testImplementation("com.davils:kaddon-testing")
}
```

The BOM pins every module to one version, so the modules are declared without one.

A Maven build imports the BOM, which manages the JVM artifact of every module:

```xml
<!-- pom.xml -->
<repositories>
    <repository>
        <id>davils</id>
        <url>https://repo.davils.com/releases</url>
    </repository>
</repositories>

<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>com.davils</groupId>
            <artifactId>kaddon-bom</artifactId>
            <version>1.2.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <dependency>
        <groupId>com.davils</groupId>
        <artifactId>kaddon-core-jvm</artifactId>
    </dependency>
</dependencies>
```

The modules that exist for the JVM alone, such as `kaddon-loader`, keep their name without `-jvm`.

## Hosts and addons

```kotlin
class Request(val path: String)
class Exchange(val trail: MutableList<String> = mutableListOf())
class Server(val routes: Extensions<String>, val calls: Pipeline<Request, Exchange>)
class Audit(val server: Server)

val Routes = extensionPoint<String>(name = "server.routes")
val Handle = PipelinePhase("handle")
val Calls = pipelineDefinition<Request, Exchange>(name = "server.calls") {
    phase(Handle)
    failurePolicy = FailurePolicy.Isolate
}

val ServerAddon = createAddon<Server>(id = "com.acme.server") {
    val routes = declare(Routes)
    val calls = declare(Calls)
    start { Server(routes = routes, calls = calls) }
}

val AuditAddon = createAddon<Audit>(id = "com.acme.audit") {
    val server = requires(ServerAddon)
    extend(Routes, "/audit")
    intercept(Calls, Handle) { request ->
        context.trail += request.path
        proceed()
    }
    health { _ -> HealthStatus.Up }
    start { Audit(server.get()) }
}

val host = kaddon(scope) {
    identity {
        name = "gateway"
        version = SemanticVersion.parse("1.0.0")
    }
    install(ServerAddon)
    install(AuditAddon)
}
host.start()

val server = checkNotNull(host.addons.find(ServerAddon))
val result = server.calls.execute(Request("/audit"), Exchange())
val routes = server.routes.values.value.map { extension -> extension.value }
host.health().status
host.stop()
```

- **Addons** are top-level values made with `createAddon`. An addon with a configuration names its builder:
  `createAddon<BillingBuilder, BillingConfiguration, Billing>(id, ::BillingBuilder) { }`, installed with
  `install(Billing) { currency = "EUR" }`. Every configuration is validated before anything starts.
- **The setup only declares**: `requires` and `optional` dependencies, `declare` of points and pipelines, `extend`,
  `intercept`, `subscribe`, `uses`, `health`, `shutdown`, `start`, `started` and `stop`. Addons start in the order of
  their `requires`; work that needs every addon goes into `started { }`.
- **Pipelines** run their interceptors phase by phase. An interceptor calls `proceed`, `proceedWith` or `finish`.
  `execute` returns a `PipelineResult`: `Completed`, `Finished`, `Failed`, `TooDeep` or `Unavailable`; with
  `FailurePolicy.Isolate` a failing interceptor is skipped and reported, with `Propagate` it ends the execution.
- **Extension points** hold the extensions of every addon as a live `StateFlow`, with a `Cardinality` and optional
  keys that must be unique. A point can be declared with a drain, which lets its addon let go of extensions before they
  leave.
- **Containment:** setups, starts, stops, drains, interceptors, health checks and listeners run contained and under the
  timeouts of the host. A coroutine that fails in the scope of an addon reaches the failure handler of the host and
  marks the addon `Failed`; the host keeps running. Once the addon repaired what failed, `AddonContext.recovered()`
  makes it `Running` again and publishes `AddonEvent.Recovered`. A failed start is final.
- **Concluding a start:** an addon calls `conclude("instance.handoff")` from its `start { }` to end the start of the
  host without a failure, such as a second instance that handed its arguments to the running one. No later addon
  starts, every started addon stops again in the reverse order, and `Host.start()` returns
  `HostOutcome.Concluded` instead of `HostOutcome.Running`. Anywhere else, `conclude` throws.
- **Telemetry:** events on the topics `kaddon.host`, `kaddon.addon`, `kaddon.extension`, `kaddon.pipeline` and
  `kaddon.service`, meters such as `kaddon.host.addons` and `kaddon.pipeline.execution.duration`, the spans
  `kaddon.addon.start` and `kaddon.pipeline.execute`, and logs below `kaddon`. They name ids, names, counts, states
  and the class of a cause, never a configuration, a setting or the message of an exception.

## Host services and grants

```kotlin
val Read = Capability("storage.read")
val StorageService = hostService<Storage>(name = "storage", capability = Read)

val Reports = createAddon<Reports>(id = "com.acme.reports") {
    uses(Read)
    start { Reports(checkNotNull(services.find(StorageService))) }
}

val host = kaddon(scope) {
    identity {
        name = "reporting"
        version = SemanticVersion.parse("1.0.0")
    }
    service(StorageService, storage)
    grants(GrantPolicy.of { allow(AddonId("com.acme.reports"), Read) })
    install(Reports)
}
```

An addon is handed a service only if it declared the capability with `uses` and the `GrantPolicy` of the host grants
it; the default policy, `GrantPolicy.DenyAll`, grants nothing. A denial returns `null`, publishes
`ServiceEvent.Denied` and is counted. Grants limit which API an addon is handed; they are not a sandbox.

## Load, unload and reload while the host runs

```kotlin
val loaded = host.load(Billing) { currency = "EUR" }
val handle = loaded.getOrNull()
val refused = loaded.failureOrNull()

val reloaded = host.reload(Billing) { currency = "CHF" }

val unloaded = host.unload(AddonId("com.acme.billing"), UnloadPolicy.Cascade)
unloaded.getOrNull()?.isClean
```

`load` checks the new addon as `kaddon { }` checks an installed one and starts it, or returns a typed `LoadFailure`.
`unload` drains the points it extends, waits for the pipeline executions that run its interceptors, stops it, withdraws
everything it brought and then releases its origin, such as its class space; `UnloadPolicy.Refuse` refuses while other
addons require it, `Cascade` unloads them first. `reload` replaces an addon in one change and rolls back to the old one
when the new one fails. Every `AddonHandle` in `Host.handles` carries the `StateFlow` of its `AddonState`.

An addon that uses the extensions of others while it works, such as a server that serves the routes other addons
contribute, declares its point with a drain:

```kotlin
val ServerAddon = createAddon<Server>(id = "com.acme.server") {
    val routes = declare(
        point = Routes,
        drain = { server, leaving -> server.drain(leaving) },
        resume = { server, staying -> server.resume(staying) },
    )
    start { Server(routes) }
}
```

- **Before anything stops,** `drain` gets every extension that is about to leave the point, once per point and change,
  and the change waits for it. The leaving addons still run with their extensions, interceptors and services, so the
  server refuses new calls and finishes the running ones; an addon that others require and its dependents drain
  together.
- **A drain ends in one of two ways:** the extensions leave the point, or `resume` gets them back because the change
  ended with `UnloadFailure.Busy` or its caller was cancelled before the first addon stopped. From the first stop on, a
  change runs to its end even if its caller is cancelled.
- **A drain never keeps an addon loaded.** `drain` and `resume` run contained and each within the `drain` timeout of
  the host, 10 seconds by default; a server with a drain timeout of its own needs a longer one here. A drain that
  fails or does not end in time is logged, named in `UnloadReport.undrained`, and the unload goes on.
- **A reload** drains the old addon; the point then holds the extensions of the new one, or again those of the old
  one. A loaded addon that fails after its start is drained too, one that fails in its start never ran.
- **A stop of the host drains no point.** Its extensions stay until the end, and an addon drains in the drain phase of
  its `shutdown { }` tasks instead.

## Signed archives in a class space

```kotlin
val anchors = TrustAnchors.of(listOf(TrustAnchor.of(releaseCertificate)))

val loader = archiveLoader(host) {
    reader = archiveReader {
        events = host.events
        limits { archiveBytes = 16 * 1_024 * 1_024 }
    }
    verifier = SignedArchiveVerifier(anchors = anchors, revocation = revocationChecker)
    visibility {
        shared { share("com.acme.api") }
    }
    timeouts { release = 2.minutes }
}

val loaded = loader.load(ArchiveSource.of(archiveBytes))
val handle = loaded.getOrNull()
val refused = loaded.failureOrNull()
```

An archive is a JAR with its manifest at `META-INF/kaddon/addon.json`, or at the path `manifest` of the reader names,
signed in the signed JAR format. The
`ArchiveReader` reads it in memory within its limits and refuses unsafe names, collisions, nested archives and
encrypted entries. `SignedArchiveVerifier` accepts it only if every entry is signed by the same signers and every
signer leads to an anchor of the application at the time of the clock. The loader checks the ranges of host and API in
the manifest, finds the addons it requires, defines its classes in a `ClassSpace` of their own and starts the addon
its `AddonEntry` returns. Every refusal is a typed `ArchiveLoadFailure`. There is no default verifier:
`ArchiveVerifiers.unverified(reason)` is the only way around verification, and every use is published and logged as a
warning.

A class space sees the packages the application shares with their subpackages, but never one that has a segment
named `internal` below a shared package, such as `com.davils.kaddon.core.internal`; an `internal` package is shared
only by its full name. A class space separates what an addon can see and link against. It is not a sandbox: code in
the same JVM can still use reflection, threads, memory and native access. Code that cannot be trusted runs in a
process of its own.

## Archives in a process of their own

```kotlin
val Invoices = RemoteChannel(ChannelName("billing.invoices"), RemoteCodecs.text(), RemoteCodecs.text())
val address = IpcAddress.Named(checkNotNull(IpcName.parseOrNull("kaddon-billing")))

val isolation = processIsolation(host) {
    launcher = processLauncher(host.scope, Dispatchers.IO)
    command = ClientCommand { _ ->
        command(javaExecutable) {
            arguments("-Xmx256m", "-cp", clientClassPath, "com.davils.kaddon.process.client.Client")
            timeout = 24.hours
        }
    }
    addresses = ClientAddresses { _ -> address }
    verifier = SignedArchiveVerifier(anchors = anchors, revocation = revocationChecker)
    restart = RestartPolicy.backoff(host = host, maxRestarts = 5, initial = 1.seconds)
}

val billing = isolation.load(ArchiveSource.of(archiveBytes)).getOrNull()
val invoice = billing?.call(Invoices, "order-42")
```

The host verifies the archive before a process starts, launches the client with the `Command` the application returns
and hands it a fresh token and the address only in its environment. The client connects, proves the token, receives the
archive, checks its digest, verifies it again with the verifier of its `ClientConfiguration` and loads it into a host of
its own. The addon joins the host as a proxy whose instance is a `RemoteAddon`: `call` reaches the channels the addon
extends on `ClientChannels.SERVED`, `notifications` the ones on `ClientChannels.PUBLISHED`. Heartbeats, the session and
the process are watched; a lost process fails the proxy addon, the `RestartPolicy` starts a new one with a new token,
and the proxy addon recovers once it runs again. The timeout of the `Command` of Knot, one minute by default, ends the
client and counts as a lost process, so an application sets a long one, at most the 24 hours of
`ProcessLimits.MAX_TIMEOUT` of Knot. `RestartPolicy.backoff` counts only restarts in a row: once a restarted process ran
for `stableAfter`, ten minutes by default, its loss is restarted at once and counted from zero again. A client that runs
until the timeout of its command is therefore restarted for as long as the addon is loaded, while one that keeps failing
soon after its start is given up after `maxRestarts` restarts.

## Manifests

```kotlin
val manifest = addonManifest(AddonId("com.acme.billing"), SemanticVersion.parse("1.2.0")) {
    name = "Billing"
    description = "Invoices and payments."
    license = "Apache-2.0"
    vendor(name = "ACME", url = "https://acme.example")
    entry = "com.acme.billing.BillingEntry"
    host = SemanticVersionRange.parse("^1.0")
    api = SemanticVersionRange.parse("^1.0")
    requires(AddonId("com.acme.ledger"), SemanticVersionRange.parse("^1.0"))
    export("com.acme.billing.api")
    uses(Capability("storage.read"))
    isolation = Isolation.Process
}

val json = JsonManifestCodec().encode(manifest)
```

`addonManifest` reports every problem at once with a code of `ViolationCodes`. `JsonManifestCodec` writes canonical
JSON and reads it with the strict and bounded parser of krypt-jose. `DefaultResolver` selects the highest version of
every addon that fits the host, the API and every other addon and orders the selection by `requires`.

## Testing

```kotlin
val logger = RecordingLogger()
val host = testHost(scope) {
    this.logger = logger
    install(ServerAddon)
}
```

`kaddon-testing` holds `testHost`, `RecordingLogger`, `RecordingTracer`, `recorderOf`, `MapSettings`,
`recordingAddon` with a `LifecycleRecorder`, `TestManifests` and, on the JVM, `TestArchives`, which builds archives
in memory and signs them with a trusted, an expired or an untrusted test signer.

## Security

See [SECURITY.md](SECURITY.md) for the threat model: what each module guarantees, what it does not and what the
application adds.

## Building

```bash
./gradlew check
```

## License

Kaddon is licensed under the [Apache License 2.0](LICENSE).
