# Security Policy

## Supported Versions

Kaddon has not been released yet. Security fixes will be released for the latest minor version of the current major
release.

## Reporting a Vulnerability

**Do not open a public issue for a security problem.**

Report it privately through GitHub's
[private vulnerability reporting](https://github.com/davils-com/kaddon/security/advisories/new),
or by email to development@davils.com.

Please include:

- the affected Kaddon version, module and target (JVM, Wasm or a native target),
- a description of the impact — what an attacker gains,
- the steps to reproduce it, ideally as a minimal Kotlin snippet or test,
- any mitigation you are already aware of.

We acknowledge a report within three working days and agree on a disclosure date with you.

## Threat Model

Kaddon is a library: it runs with the privileges of the application that uses it. The application is trusted: its
code, its configuration of a host, its trust anchors, its grant policy, its commands and addresses and the logger,
tracer, meter registry and event bus it hands to Kaddon. Everything else may be hostile or broken:

- the bytes of an archive and everything in it: its manifest, its names, its classes and its resources,
- the code of an addon, whether it was installed, loaded from an archive or runs in a client process,
- settings, names and ids that reach Kaddon from outside the application,
- every byte a client process sends to its server, and every byte a server sends to a client.

Kaddon defends the host against these inputs as far as its level allows: an archive, a manifest or a message is
refused before it can do harm; an addon is contained so that its failure does not end the host; and what an addon can
reach is limited by what it declares and is granted. How far each module goes, and where it stops, is described
below. The strongest boundary Kaddon offers is a process of its own, and even that boundary is only as strong as the
operating system around it.

### Verification of Archives

`kaddon-archive` reads an archive only from an `ArchiveSource`, entirely in memory, and never from the filesystem.

- **Limits before work.** The bytes of the archive, the number of entries, the bytes of an entry, the bytes of all
  entries, the compression ratio of the whole archive, the length of a name and the depth of a path are bounded by
  `ArchiveLimits` within the maxima of `Limits`. Inflated bytes are counted while they are inflated, so an archive
  that claims small sizes and inflates without end is stopped at its limit.
- **Names.** Only the local headers are parsed, and `Archive.entries` is the single view of the entries that every
  later step uses. Absolute names, backslashes, `.`, `..` and empty segments, characters that `SafeText` does not
  accept, duplicates, names that collide once they are normalised to NFKC and folded, nested archives, encrypted
  entries and a missing or duplicate manifest are refused.
- **Signatures.** `SignedArchiveVerifier` accepts a signed JAR only if krypt verifies the CMS signature of every block
  under the policy of the application, a verifying `JarInputStream` finds no changed entry, every entry a signature
  file names is present, every entry except `META-INF/MANIFEST.MF` and the signature files is signed by the same
  signers, and every signer leads to a trust anchor of the application at the time of its clock, is valid for code
  signing and, with a revocation checker, is known not to be revoked. A time-stamp is not honoured, so an archive
  whose signer expired is refused.
- **Fail closed.** Loading needs an `ArchiveVerifier`; there is no default that accepts every archive.
  `DigestPinning` accepts exactly the digests of an allowlist, and `ArchiveVerifiers.allOf` and `anyOf` combine
  verifiers. `ArchiveVerifiers.unverified(reason)` is the only way around verification; every load through it
  publishes `ArchiveEvent.VerificationDisabled` and logs a warning.

Verification proves who signed an archive, not that the archive is harmless. It does not make the code of a trusted
signer safe, and a stolen signing key signs hostile archives that verify. Peak memory while an archive is read and
verified is about three times its limit of total bytes.

### In-Process Class Spaces

`kaddon-loader` defines the classes of a verified archive in a `ClassSpace` of its own, from memory.

What it guarantees:

- A class space has no parent. It resolves a class only through a declared route: the exported packages of the
  platform modules of the boot layer without the denied ones (by default `jdk.internal`, `sun.misc`, `sun.reflect` and
  the module `jdk.unsupported`), the shared packages of the host, the packages that the running addons it requires
  export, and its own classes. Every other class is a `ClassNotFoundException`, published as a denial (at most 16
  events per space), counted and logged by name only.
- A shared package is shared with its subpackages, but never with a package that has a segment named `internal`
  below it: the default share `com.davils.kaddon.core` does not open `com.davils.kaddon.core.internal`, and the same
  holds for Kore, konfetti, kollect and Knot and for every package the application shares. Such a package is denied
  like every other class outside the routes. An `internal` package is shared only when the application names it in
  full. The defaults name only the `internal` packages that compiled Kotlin code links against: `kotlin.internal`,
  `kotlin.jvm.internal` and `kotlin.coroutines.jvm.internal`, which the Kotlin compiler and the inline functions of
  the standard library call, and `kotlinx.coroutines.internal` and `kotlinx.coroutines.flow.internal`, which inline
  functions of the coroutines call.
- It never defines a class of `java`, `javax`, `kotlin`, a package under a shared package, its `internal` packages
  included, or a package a dependency exports, so an archive cannot replace a class of the host.
- It loads no native library through its own path, reads no file and serves its resources from memory under opaque
  `kaddon:` URLs.
- Once its addon is unloaded and its origin released, it refuses every further load, and it is watched until it
  becomes unreachable; a space that is still reachable after the release timeout is reported.

What it does not guarantee:

- **A class space is not a sandbox.** Code in it runs in the JVM of the host with the full rights of that JVM. It can
  use reflection, start threads, allocate memory, call `System.load` and reach every class and every static state
  of the host that a shared package exposes.
- Closing the `internal` packages only keeps an addon from naming and linking against their classes. The JVM does not
  enforce Kotlin's `internal`, so every member that is `internal` in Kotlin but public to the JVM stays callable on a
  shared class. Reflection on an object of a shared public class still reaches its private state, the objects it
  holds and the classes of those objects, `internal` ones included, and their class loader. The defaults share the
  Kotlin standard library, the coroutines, `com.davils.kaddon.core`, Kore and the parts of konfetti, kollect and Knot
  the API of kaddon-core names, each with whatever such reflection reaches from it.
- There is no bound on CPU, memory or time. The constructor of the entry point is not timed, and an addon can block
  the threads it is called on.
- The detection of retained class spaces reports a leak; it cannot force a space to be unloaded.

Code that cannot be trusted runs in a process of its own.

### Host Services and Grants

An addon reaches the host only through its `AddonContext`, its dependencies, the extension points and pipelines it
takes part in and the services it is handed.

- A host service is handed to an addon only if the addon declared its capability with `uses` and the `GrantPolicy`
  of the host grants that capability to that addon. The default policy, `GrantPolicy.DenyAll`, grants nothing, and a
  policy that throws denies. A denial returns `null`, publishes `ServiceEvent.Denied`, is counted and is logged with
  the names of the addon, the service and the capability only.
- A service, an extension and the instance of an addon are checked against the class their key, point or addon
  recorded, so a hostile addon cannot hand out an object of another type.
- Ids, names, counts of addons, interceptors, extensions, declarations, services and grants are bounded by `Limits`
  before the work grows with them, and a pipeline execution is bounded in depth.
- `toString`, events and log records show ids, names, counts, states and the class of a cause, never a
  configuration value, a setting, the message of an exception or a secret.
- A failure in the scope of an addon reaches the failure handler and `AddonEvent.Failed`, never the scope of the host.
  An addon can mark only itself as recovered, and only from a failure while it ran.

Grants are least-authority API exposure, not a sandbox: they decide which API an addon is handed, not what its code
can do. An addon in the same JVM can reach a service through a shared class or through reflection without a grant.
An addon in a process of its own runs in the host its client creates, which offers no service of the application.

### The Wire Protocol

`kaddon-remote` carries everything between a server and a client. Nothing else crosses a process boundary: no Java
serialization, no shared memory, no file.

- **Framing.** A message travels as a frame with a four-byte big-endian length. The length is checked against
  `Limits.MAX_FRAME_BYTES` before a single byte of the frame is allocated, and a connection may deliver any part of
  the stream without changing what is read.
- **Encoding.** A message is canonical CBOR, written with the codec of krypt-cose and read by a decoder that refuses
  unknown, duplicate, missing and mistyped keys, every non-canonical encoding and every value beyond `Limits` with a
  typed `ProtocolFailure`, and never throws.
- **Handshake.** The client proves a token of the server, compared in constant time, and both sides agree on the version
  of the protocol before anything else is accepted.
- **Archive.** The archive travels in bounded parts and is checked against its SHA-256 digest before the client uses it.
- **Calls and notifications.** Calls on a `RemoteChannel` carry a correlation id, are limited in flight and end
  within a timeout on the clock of the host. Notifications on a `NotificationChannel` pass a bounded buffer that drops
  or closes. Log records of the client are rate-limited, and their texts are bounded.
- **Violations.** A stray reply or a notification beyond the buffer is dropped and counted or closes the session, as
  the `ViolationPolicy` says; every other breach of the protocol closes the session. Events on `kaddon.remote`, meters
  and logs show types, ids, counts and states, never a token, a payload or a setting.

The protocol does not encrypt and does not authenticate beyond the token. It relies on a connection that only the
current user reaches.

### Process Isolation

`kaddon-process-server` runs an addon in a JVM of its own and treats everything that comes back from it as hostile. It
guarantees that the host verifies the archive before a process starts, that the client loads exactly the archive the
server sent, that every message is bounded and checked, that a call, a start, a stop and a heartbeat end within their
timeouts, that a lost or unresponsive child is ended and restarted only as the `RestartPolicy` allows, that nothing
the child prints reaches the logger of the host as more than a count or bounded text, and that the process tree of
the child is ended on unload, on a give-up and when the host is cancelled.

It does not guarantee more than the operating system gives it. The child runs as the same user as the host, without
a sandbox of the operating system: it can read and write what that user can, open network connections, use any
amount of CPU, memory and disk and start processes of its own. An application that runs addons it does not trust adds
what its platform offers through the `Command` of `ClientCommand` and the options of the JVM: a separate user,
seccomp or a comparable system call filter, a container or a namespace, and limits of CPU, memory, files and
processes.

The token and the address are the only proof of the child. The host draws a fresh token of 32 random bytes for every
start and restart and hands it and the address to the child only in its environment, never on its command line. It
listens on the address only for the current user, accepts exactly one connection and compares the token in constant
time. A process of the same user that reads the environment of the child can take its place, and one that connects
first without the token makes the start fail; the application therefore runs no code of that user it does not trust
beside the host.

Two properties of the processes matter for availability:

- **The timeout of the command.** The `Command` of Knot ends the process once its `timeout` passed, one minute by
  default and at most `ProcessLimits.MAX_TIMEOUT` of Knot, 24 hours. The end of the client counts as a lost process:
  the proxy addon fails and the `RestartPolicy` decides. An application therefore sets a long timeout for the client.
  `RestartPolicy.backoff` counts only restarts in a row: a restarted process that runs for its `stableAfter`, ten
  minutes by default and from `Limits.MIN_STABLE_AFTER` to `Limits.MAX_STABLE_AFTER`, ends the row, so its loss is
  restarted at once and counted from zero again. A client that runs until the timeout of its command, longer than
  the stable period, is restarted after every such end for as long as the addon is loaded, while a client that keeps
  failing within the stable period is given up after `maxRestarts` restarts. A process that keeps running for the
  stable period before it fails is restarted without end as well, at most once per stable period.
- **Threads of the addon.** The client ends by returning from `main`, never through `System.exit`. A hostile addon that
  starts non-daemon threads can keep the JVM of the client alive after its session ended; the host then ends the
  process tree once the stop timeout passed. The application keeps the stop timeout short enough for its needs.

Without a `ClientConfiguration` the client pins the digest the server sent, which proves only that it loads the
archive its server verified. An application that does not trust the server side of the connection, or wants a second
check, registers a configuration whose `verifier` checks signatures in the client too.

### What the Application Must Add

Kaddon gives the application the means to run addons safely; the application decides how safe. It must:

- **Choose its trust.** Keep the trust anchors and the signing keys of its addons under its own control, use a
  revocation checker, keep its clock trustworthy, and never use `ArchiveVerifiers.unverified` outside of tests.
- **Grant the least.** Grant each addon only the capabilities it needs, share as few packages with class spaces as
  possible, and deny the platform modules and packages an addon has no business with.
- **Choose the boundary by trust.** Run only addons it trusts in the host or in a class space, and every other addon in
  a process of its own.
- **Confine the processes.** Start clients under a separate user, in a container or namespace, with a system call
  filter and with limits of CPU, memory, files and processes, through the `Command` it returns; and run no untrusted
  code as the user of the host.
- **Choose addresses and timeouts.** Return an address no other user can reach, set a long timeout for the client
  command and timeouts of the host and of `kaddon-process-server` that fit its service, and a restart policy that fits
  them.
- **Bound its inputs.** Hand Kaddon archive sources, settings and names within the limits it can afford, and keep
  secrets out of settings unless the addon may see them.
- **Watch the events.** Consume the events, meters and logs of Kaddon, alert on `VerificationDisabled`, denials,
  failures, losses, give-ups and retained class spaces, and keep its logger, tracer and event bus fast, because they
  are called on the threads of the host.

## Scope

The following are **in scope**:

- an archive, a manifest, a frame or a message that makes Kaddon use memory or CPU beyond its `Limits`, or that is
  accepted although a rule refuses it,
- an archive that loads although its verification failed, or a class space that defines or resolves a class beyond
  its declared routes,
- a service, an extension or an instance of a type other than the one its key, point or addon recorded,
- a service handed to an addon without its capability and its grant,
- something of an unloaded addon that stays reachable from the host, or an origin released twice or not at all,
- a failure of an addon that reaches the scope of the host or stops the host,
- a token, a setting, a configuration value, a payload or the message of an exception that reaches a `toString`, an
  event, a meter or a log record, or untrusted text that reaches one unescaped,
- a client that is not ended on unload, on a give-up or when its host is cancelled,
- a file read or written, or a standard stream written, by Kaddon itself.

The following are **not** vulnerabilities in Kaddon:

- what the code of an addon does in the same JVM, inside the rights of that JVM, as described for class spaces,
- what a client process does inside the rights of its user and the confinement of the application,
- a vulnerability in the JDK, Node.js, the platform libraries of Kotlin/Native, the Kotlin standard library, Kore,
  krypt, Konnect, Knot, kollect, konfetti or kontinuity — report those to the respective project.

## Verifying a Release

Releases are published to `https://repo.davils.com/releases` and signed with the release key of Davils; its
fingerprint is published in this section with the first release, so a consumer can pin it as a `trusted-key` in its
own `gradle/verification-metadata.xml`. A release also carries a signed build provenance attestation made by the
GitHub Actions run that built it:

```bash
gh attestation verify kaddon-core-jvm-1.0.0.jar --repo davils-com/kaddon --signer-repo davils-com/kotlin-workflow
```

Snapshots in `https://repo.davils.com/snapshots` are neither signed nor attested and are not meant for production.
