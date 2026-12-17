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

package com.davils.kaddon.archive.internal

import com.davils.kaddon.archive.Archive
import com.davils.kaddon.archive.verification.SignerIdentity
import com.davils.kaddon.archive.verification.TrustAnchors
import com.davils.kaddon.archive.verification.Verification
import com.davils.kaddon.archive.verification.VerificationFailure
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.getOrElse
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.core.outcome.map
import com.davils.kore.core.outcome.mapFailure
import com.davils.krypt.cms.Cms
import com.davils.krypt.primitive.Crypto
import com.davils.krypt.x509.Certificate
import com.davils.krypt.x509.Certificates
import com.davils.krypt.x509.extension.KeyPurposes
import com.davils.krypt.x509.path.PathFailure
import com.davils.krypt.x509.path.PathValidation
import com.davils.krypt.x509.path.PathValidator
import com.davils.krypt.x509.path.RevocationChecker
import com.davils.krypt.x509.path.ValidationParameters
import kotlinx.io.bytestring.ByteString
import kotlin.time.Clock

private const val NAME: String = "signed"

private val PATH_FAILURES: Map<PathFailure, VerificationFailure> = mapOf(
    PathFailure.Expired to VerificationFailure.Expired,
    PathFailure.Revoked to VerificationFailure.Revoked,
)

internal class SignedVerification(
    private val anchors: TrustAnchors,
    private val revocation: RevocationChecker?,
    private val crypto: Crypto,
    private val clock: Clock,
) {
    private val cms: Cms = Cms(crypto)
    private val certificates: Certificates = Certificates(crypto)

    suspend fun verify(archive: Archive): Outcome<Verification, VerificationFailure> {
        val attempt = attempted { verified(archive) }
        return attempt.getOrElse { cause -> Outcome.Failure(VerificationFailure.Faulted(cause::class)) }
    }

    private suspend fun verified(archive: Archive): Outcome<Verification, VerificationFailure> {
        val signers = signersOf(archive)
        val identities = signers.flatMap { found -> identitiesOf(found) }
        return identities.map { found ->
            Verification(digest = archive.digest, signers = ordered(found), verifier = NAME, isVerified = true)
        }
    }

    private suspend fun signersOf(archive: Archive): Outcome<List<BlockSigner>, VerificationFailure> {
        val blocks = blocksOf(archive.entries).getOrElse { failure -> return Outcome.Failure(failure) }
        val signers = blocks.traversed { block -> signerOf(block) }
        return signers.flatMap { found -> covered(archive, found) }
    }

    private suspend fun signerOf(block: SignatureBlock): Outcome<BlockSigner, VerificationFailure> {
        val decoded = cms.decodeSigned(block.block)
        val signed = decoded.getOrNull()?.takeIf { data -> data.signers.size == 1 }
            ?: return Outcome.Failure(VerificationFailure.Malformed)
        val verified = cms.verify(signedData = signed, content = block.signatureFile)
        val refused = verified.mapFailure(VerificationFailure::SignatureRefused)
        return refused.flatMap { found ->
            signerOf(leaf = found.single().certificate, certificates = signed.certificates, block = block)
        }
    }

    private suspend fun identitiesOf(signers: List<BlockSigner>): Outcome<List<SignerIdentity>, VerificationFailure> {
        val asked = attempted { anchors.anchors() }
        val trusted = asked.getOrElse { cause -> return Outcome.Failure(VerificationFailure.Faulted(cause::class)) }
        val validator = PathValidator(crypto = crypto, anchors = trusted, revocation = revocation)
        val parameters = ValidationParameters(at = clock.now(), purpose = KeyPurposes.CodeSigning)
        return signers.traversed { signer -> identityOf(validator, signer, parameters) }
    }

    private suspend fun identityOf(
        validator: PathValidator,
        signer: BlockSigner,
        parameters: ValidationParameters,
    ): Outcome<SignerIdentity, VerificationFailure> {
        val validation = validator.validate(
            leaf = signer.leaf,
            intermediates = signer.certificates,
            parameters = parameters,
        )
        return when (validation) {
            is PathValidation.Valid -> Outcome.Success(identityOf(signer, validation))
            is PathValidation.Invalid -> Outcome.Failure(PATH_FAILURES[validation.failure] ?: untrusted(validation))
        }
    }

    private suspend fun identityOf(signer: BlockSigner, path: PathValidation.Valid): SignerIdentity {
        val leaf = signer.leaf
        return SignerIdentity(
            subject = leaf.subject,
            issuer = leaf.issuer,
            serial = leaf.serialNumber,
            fingerprint = certificates.fingerprint(leaf),
            path = path.path,
            anchor = path.anchor,
        )
    }

    private companion object {
        private fun signerOf(
            leaf: Certificate,
            certificates: List<Certificate>,
            block: SignatureBlock,
        ): Outcome<BlockSigner, VerificationFailure> {
            val parsed = isolated { signedNamesOf(block.signatureFile) }
            val names = parsed.getOrElse { return Outcome.Failure(VerificationFailure.Malformed) }
            return Outcome.Success(BlockSigner(leaf = leaf, certificates = certificates, names = names))
        }

        private fun covered(
            archive: Archive,
            signers: List<BlockSigner>,
        ): Outcome<List<BlockSigner>, VerificationFailure> {
            val viewed = isolated { jarViewOf(archive.bytes) }
            val view = viewed.getOrElse { cause -> return Outcome.Failure(jarFailureOf(cause)) }
            val leaves = signers.mapTo(hashSetOf()) { signer -> signer.leaf.encoded }
            val problem = unknownOf(archive, view) ?: missingOf(archive, signers) ?: unsignedOf(view)
                ?: mixedOf(view, leaves)
            return outcomeOf(signers, problem)
        }

        private fun unknownOf(archive: Archive, view: JarView): VerificationFailure? {
            val names = archive.entries.keys
            val manifests = names.filter { name -> name.equals(JAR_MANIFEST, ignoreCase = true) }
            val consumed = manifests.takeIf { view.hasManifest }.orEmpty()
            val seen = view.signers.keys + consumed
            val unknown = seen - names + (names - seen)
            return unknown.firstOrNull()?.let { name -> VerificationFailure.UnknownEntry(shown(name)) }
        }

        private fun missingOf(archive: Archive, signers: List<BlockSigner>): VerificationFailure? {
            val names = archive.entries.keys
            val missing = signers.firstNotNullOfOrNull { signer -> signer.names.firstOrNull { name -> name !in names } }
            return missing?.let { name -> VerificationFailure.MissingEntry(shown(name)) }
        }

        private fun unsignedOf(view: JarView): VerificationFailure? {
            val unsigned = view.signers.entries.firstOrNull { (name, found) -> !isExempt(name) && found.isEmpty() }
            return unsigned?.let { entry -> VerificationFailure.PartiallySigned(shown(entry.key)) }
        }

        private fun mixedOf(view: JarView, leaves: Set<ByteString>): VerificationFailure? {
            val contents = view.signers.filterKeys { name -> !isExempt(name) }
            val sets = contents.values.toSet()
            return VerificationFailure.MixedSigners.takeUnless { sets == setOf(leaves) }
        }

        private fun jarFailureOf(cause: Throwable): VerificationFailure {
            if (cause is SecurityException) return VerificationFailure.Tampered
            return VerificationFailure.Malformed
        }

        private fun untrusted(validation: PathValidation.Invalid): VerificationFailure =
            VerificationFailure.Untrusted(validation.failure)
    }
}
