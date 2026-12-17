# Security Policy

## Supported Versions

Kaddon has not been released yet. Security fixes will be released for the latest minor version of the current major
release.

## Process Isolation

`kaddon-process` runs an addon in a JVM of its own and treats everything that comes back from it as hostile. It
guarantees that the host verifies the archive before a process starts, that the agent loads exactly the archive the
host sent, that every message is bounded and checked, that a call, a start, a stop and a heartbeat end within their
timeouts, that a lost or unresponsive child is ended and restarted only as the `RestartPolicy` allows, that nothing
the child prints reaches the logger of the host as more than a count or bounded text, and that the process tree of
the child is ended on unload, on a give-up and when the host is cancelled.

It does not guarantee more than the operating system gives it. The child runs as the same user as the host, without
a sandbox of the operating system: it can read and write what that user can, open network connections, use any
amount of CPU, memory and disk and start processes of its own. An application that runs addons it does not trust adds
what its platform offers through the `Command` of `AgentCommand` and the options of the JVM: a separate user,
seccomp or a comparable system call filter, a container or a namespace, and limits of CPU, memory, files and
processes.

The token and the address are the only proof of the child. The host draws a fresh token of 32 random bytes for every
start and restart and hands it and the address to the child only in its environment, never on its command line. It
listens on the address only for the current user, accepts exactly one connection and compares the token in constant
time. A process of the same user that reads the environment of the child can take its place, and one that connects
first without the token makes the start fail; the application therefore runs no code of that user it does not trust
beside the host.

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
