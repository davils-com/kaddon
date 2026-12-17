/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.davils.kaddon.testing

import com.davils.kaddon.manifest.AddonManifest
import com.davils.kaddon.manifest.Manifests
import com.davils.kaddon.manifest.codec.JsonManifestCodec
import com.davils.kaddon.testing.internal.MAIN_SECTION
import com.davils.kaddon.testing.internal.MANIFEST_PATH
import com.davils.kaddon.testing.internal.archiveOf
import com.davils.kaddon.testing.internal.entriesOf
import com.davils.kaddon.testing.internal.isSignatureRelated
import com.davils.kaddon.testing.internal.rawZipOf
import com.davils.kaddon.testing.internal.sectionOf
import com.davils.kaddon.testing.internal.signatureFileOf
import com.davils.krypt.cms.Cms
import com.davils.krypt.core.algorithm.DigestAlgorithm
import com.davils.krypt.core.algorithm.KeyType
import com.davils.krypt.primitive.Crypto
import com.davils.krypt.primitive.signature.Signer
import com.davils.krypt.x509.Certificate
import com.davils.krypt.x509.Certificates
import com.davils.krypt.x509.extension.KeyPurposes
import com.davils.krypt.x509.extension.KeyUsage
import com.davils.krypt.x509.name.distinguishedName
import kotlinx.io.bytestring.ByteString
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * Addon archives for tests, built and signed in memory: a JAR with the manifest of the addon at [Manifests.PATH],
 * unsigned, signed by one or more [TestSigner]s, or changed after it was signed. Nothing touches the filesystem.
 *
 * ```
 * val archives = TestArchives.create()
 * val unsigned = archives.archive(TestManifests.manifest("com.acme.billing"), classes)
 * val signed = archives.sign(unsigned, archives.trusted)
 * val partly = archives.withEntry(signed, "com/acme/billing/Extra.class", extra)
 * val hidden = archives.withLeadingEntry(signed, "com/acme/billing/Hidden.class", extra)
 * ```
 *
 * A signature follows the signed JAR file format of the JDK: `META-INF/MANIFEST.MF` holds the SHA-256 digest of
 * every entry, `META-INF/<name>.SF` the digests of the manifest and of its sections, and `META-INF/<name>.EC` a
 * detached CMS signature of the `.SF` file by ECDSA P-256 with SHA-256, with signed attributes and the certificate
 * chain of the signer. A `JarInputStream` that verifies reports the signers of every signed entry.
 *
 * Every key and certificate is created by [create] and lives only in memory; none of them is fit for anything but
 * tests. The archives are reproducible: the same entries signed by the same signer give the same bytes, except for
 * the signature itself.
 *
 * @property anchor the root certificate of the authority of [trusted] and [expired], the trust anchor of a test.
 * @property trusted a signer with a valid certificate of [anchor].
 * @property expired a signer whose certificate of [anchor] expired a day before [create] ran.
 * @property untrusted a signer with a valid certificate of another authority, which [anchor] does not trust.
 * @since 1.0.0
 */
public class TestArchives private constructor(
    private val crypto: Crypto,
    private val keys: Map<TestSigner, Signer>,
    public val anchor: Certificate,
    public val trusted: TestSigner,
    public val expired: TestSigner,
    public val untrusted: TestSigner,
) {
    private val codec: JsonManifestCodec = JsonManifestCodec()

    /**
     * Builds an unsigned archive with [manifest] at [Manifests.PATH] and [entries], in that order.
     *
     * @param manifest the manifest of the addon.
     * @param entries the other entries by name, such as `com/acme/billing/Billing.class`.
     * @return the bytes of the archive.
     * @throws IllegalArgumentException if [entries] names [Manifests.PATH].
     * @since 1.0.0
     */
    public fun archive(manifest: AddonManifest, entries: Map<String, ByteString> = emptyMap()): ByteString {
        require(Manifests.PATH !in entries) { "The manifest of the addon is given as manifest" }
        val described = mapOf(Manifests.PATH to codec.encode(manifest))
        return archive(described + entries)
    }

    /**
     * Builds an unsigned archive of exactly [entries], in their order, such as one with a broken manifest or none.
     *
     * @param entries the entries by name.
     * @return the bytes of the archive.
     * @since 1.0.0
     */
    public fun archive(entries: Map<String, ByteString>): ByteString {
        val listed = entries.map { (name, content) -> name to content.toByteArray() }
        return ByteString(archiveOf(listOf(MANIFEST_PATH to MAIN_SECTION) + listed))
    }

    /**
     * Signs every entry of [archive] that is not part of a signature by [signer].
     *
     * The signatures of earlier signers stay; they cover the entries that were there when they signed, so signing,
     * adding an entry with [withEntry] and signing again gives an archive whose signers differ between entries.
     *
     * @param archive the archive, as [archive] built it.
     * @param signer the signer, such as [trusted].
     * @return the bytes of the signed archive.
     * @throws IllegalArgumentException if [signer] is not one of these archives.
     * @since 1.0.0
     */
    public suspend fun sign(archive: ByteString, signer: TestSigner): ByteString {
        require(signer in keys) { "The signer belongs to other test archives" }
        val entries = entriesOf(archive.toByteArray())
        val signatures = entries.filter { (name, _) -> isSignatureRelated(name) && name != MANIFEST_PATH }
        val contents = entries.filterNot { (name, _) -> isSignatureRelated(name) }
        val sections = contents.map { (name, content) -> name to sectionOf(name, digestOf(content)) }
        val manifest = sections.fold(MAIN_SECTION) { bytes, (_, section) -> bytes + section }
        val signatureFile = signatureFileOf(
            manifestDigest = digestOf(manifest),
            mainDigest = digestOf(MAIN_SECTION),
            sections = sections.map { (name, section) -> name to digestOf(section) },
        )
        val block = blockOf(signatureFile, signer)
        val signed = listOf(
            "META-INF/${signer.name}.SF" to signatureFile,
            "META-INF/${signer.name}.EC" to block,
        )
        val others = signatures.filterNot { (name, _) -> signed.any { (own, _) -> own == name } }
        return ByteString(archiveOf(listOf(MANIFEST_PATH to manifest) + others + signed + contents))
    }

    /**
     * Puts [content] at [name] into [archive] without touching its signatures: a new name is added as the last entry,
     * which no signer covers, and an existing name gets the new content, whose digest no longer matches.
     *
     * @param archive the archive.
     * @param name the name of the entry.
     * @param content the content of the entry.
     * @return the bytes of the changed archive.
     * @since 1.0.0
     */
    public fun withEntry(archive: ByteString, name: String, content: ByteString): ByteString {
        val entries = entriesOf(archive.toByteArray())
        val added = name to content.toByteArray()
        val isPresent = entries.any { (found, _) -> found == name }
        val replaced = entries.map { entry -> added.takeIf { entry.first == name } ?: entry }
        val changed = replaced.takeIf { isPresent } ?: entries + added
        return ByteString(archiveOf(changed))
    }

    /**
     * Builds an archive of exactly [entries], in their order and compressed, with nothing added: a name may repeat,
     * a name may break every rule of a reader, and a content may be as large and as compressible as a test needs,
     * such as a zip bomb, a second manifest or an entry with `..` in its name.
     *
     * @param entries the entries, names and contents.
     * @return the bytes of the archive.
     * @since 1.0.0
     */
    public fun rawArchive(entries: List<Pair<String, ByteString>>): ByteString {
        val listed = entries.map { (name, content) -> name to content.toByteArray() }
        return ByteString(rawZipOf(listed))
    }

    /**
     * Puts [content] at [name] before every other entry of [archive], before `META-INF/MANIFEST.MF` too, where a
     * `JarInputStream` no longer finds the manifest and so verifies nothing.
     *
     * @param archive the archive.
     * @param name the name of the entry.
     * @param content the content of the entry.
     * @return the bytes of the changed archive.
     * @since 1.0.0
     */
    public fun withLeadingEntry(archive: ByteString, name: String, content: ByteString): ByteString {
        val entries = entriesOf(archive.toByteArray())
        val leading = name to content.toByteArray()
        return ByteString(rawZipOf(listOf(leading) + entries))
    }

    /**
     * Removes every entry named [name] from [archive] without touching its signatures, such as the signature file of
     * a signer whose signature block stays.
     *
     * @param archive the archive.
     * @param name the name of the entries to remove.
     * @return the bytes of the changed archive.
     * @since 1.0.0
     */
    public fun withoutEntry(archive: ByteString, name: String): ByteString {
        val entries = entriesOf(archive.toByteArray())
        return ByteString(rawZipOf(entries.filterNot { (found, _) -> found == name }))
    }

    /**
     * Marks the entry [name] of [archive] as encrypted in its headers, while its content stays as it was, so a
     * reader that ignores the mark would read it.
     *
     * @param archive the archive.
     * @param name the name of the entry to mark.
     * @return the bytes of the changed archive.
     * @since 1.0.0
     */
    public fun withEncryptedEntry(archive: ByteString, name: String): ByteString {
        val entries = entriesOf(archive.toByteArray())
        return ByteString(rawZipOf(entries, encrypted = name))
    }

    /**
     * Shows the names of the signers.
     *
     * @return the archives as text.
     * @since 1.0.0
     */
    override fun toString(): String = "TestArchives(signers=[$trusted, $expired, $untrusted])"

    private suspend fun digestOf(bytes: ByteArray): ByteArray {
        val digest = crypto.digests.digest(ByteString(bytes), DigestAlgorithm.Sha256)
        return digest.toByteArray()
    }

    private suspend fun blockOf(signatureFile: ByteArray, signer: TestSigner): ByteArray {
        val signed = Cms(crypto).sign(ByteString(signatureFile)) {
            isDetached = true
            signer(keys.getValue(signer), signer.certificate)
            certificates(signer.chain.drop(1))
        }
        return signed.encoded.toByteArray()
    }

    /**
     * Creates the authorities and signers of the archives.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val TRUSTED: String = "TRUSTED"
        private const val EXPIRED: String = "EXPIRED"
        private const val UNTRUSTED: String = "STRANGER"
        private val LIFETIME: Duration = 365.days
        private val SKEW: Duration = 1.hours
        private val EXPIRY: Duration = 1.days

        /**
         * Creates two authorities with fresh P-256 keys, a trusted one whose root is [anchor] and a stranger, and the
         * signers [trusted], [expired] and [untrusted], valid from an hour before now unless they expired.
         *
         * @param crypto the crypto of krypt that creates the keys and signs, the default environment unless a test
         *   needs another clock or policy.
         * @return the archives.
         * @since 1.0.0
         */
        public suspend fun create(crypto: Crypto = Crypto()): TestArchives {
            val now = crypto.environment.clock.now()
            val trusted = authorityOf(crypto, name = "kaddon test root", now = now)
            val stranger = authorityOf(crypto, name = "kaddon test stranger", now = now)
            val valid = trusted.signerOf(TRUSTED, from = now - SKEW, until = now + LIFETIME)
            val expired = trusted.signerOf(EXPIRED, from = now - LIFETIME, until = now - EXPIRY)
            val untrusted = stranger.signerOf(UNTRUSTED, from = now - SKEW, until = now + LIFETIME)
            return TestArchives(
                crypto = crypto,
                keys = mapOf(valid, expired, untrusted),
                anchor = trusted.root,
                trusted = valid.first,
                expired = expired.first,
                untrusted = untrusted.first,
            )
        }

        private suspend fun authorityOf(crypto: Crypto, name: String, now: Instant): Authority {
            val certificates = Certificates(crypto)
            val pair = crypto.keys.generate(KeyType.P256)
            val signer = crypto.signatures.signer(pair.privateKey)
            val subject = distinguishedName { commonName(name) }
            val identifier = certificates.keyIdentifier(pair.publicKey)
            val root = certificates.issue(signer) {
                this.subject = subject
                publicKey = pair.publicKey
                notBefore = now - SKEW
                notAfter = now + LIFETIME
                extensions {
                    basicConstraints(isCa = true)
                    keyUsage(setOf(KeyUsage.KeyCertSign, KeyUsage.CrlSign))
                    subjectKeyIdentifier(identifier)
                }
            }
            return Authority(crypto = crypto, certificates = certificates, signer = signer, root = root)
        }
    }

    private class Authority(
        private val crypto: Crypto,
        private val certificates: Certificates,
        private val signer: Signer,
        val root: Certificate,
    ) {
        suspend fun signerOf(name: String, from: Instant, until: Instant): Pair<TestSigner, Signer> {
            val pair = crypto.keys.generate(KeyType.P256)
            val identifier = certificates.keyIdentifier(signer.publicKey)
            val certificate = certificates.issue(signer) {
                subject { commonName("kaddon test signer ${name.lowercase()}") }
                issuer = root.subject
                publicKey = pair.publicKey
                notBefore = from
                notAfter = until
                extensions {
                    basicConstraints(isCa = false)
                    keyUsage(setOf(KeyUsage.DigitalSignature))
                    extendedKeyUsage(listOf(KeyPurposes.CodeSigning))
                    authorityKeyIdentifier(identifier)
                }
            }
            val keySigner = crypto.signatures.signer(pair.privateKey)
            return TestSigner(name = name, chain = listOf(certificate, root)) to keySigner
        }
    }
}
