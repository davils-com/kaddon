# Kaddon

The addon system of Davils for Kotlin Multiplatform: addons in the manner of Ktor with configurations, dependencies,
interceptor pipelines, extension points, events and health, installed when a host starts or loaded and unloaded while
it runs; and on the JVM, addon archives loaded at runtime, verified against a trust store, each in its own class space
or in a process of its own.

Kaddon is built for hosts in critical infrastructure. It reads nothing from the filesystem and writes nothing to it:
every source of an archive, every trust anchor, every setting and every transport is an interface the application
provides.

Kaddon is in development. The modules, examples and the threat model follow with the first version.

## License

Kaddon is licensed under the [Apache License 2.0](LICENSE).
