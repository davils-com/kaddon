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

package com.davils.kaddon.remote.session

import com.davils.kaddon.remote.Limits
import com.davils.kaddon.remote.ViolationCodes
import com.davils.kaddon.remote.fixture.checkEquality
import com.davils.kore.core.validation.report.ValidationException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private fun options(block: SessionOptionsBuilder.() -> Unit): SessionOptions {
    val builder = SessionOptionsBuilder()
    builder.block()
    return builder.build()
}

class OptionsTest : FunSpec({
    context("the options of a session") {
        test("default to bounded limits, closing on stray replies and dropping on overflow") {
            val defaults = options {}
            defaults.maxInFlight shouldBe SessionOptionsBuilder.DEFAULT_IN_FLIGHT
            defaults.notificationBuffer shouldBe SessionOptionsBuilder.DEFAULT_NOTIFICATION_BUFFER
            defaults.logRate shouldBe SessionOptionsBuilder.DEFAULT_LOG_RATE
            defaults.archiveBytes shouldBe SessionOptionsBuilder.DEFAULT_ARCHIVE_BYTES
            defaults.replies shouldBe ViolationPolicy.Close
            defaults.overflow shouldBe ViolationPolicy.Drop
            defaults.timeouts shouldBe Timeouts.DEFAULT
            defaults.toString() shouldBe "SessionOptions(timeouts=${defaults.timeouts}, maxInFlight=64, " +
                "notificationBuffer=64, logRate=100, archiveBytes=67108864, replies=Close, overflow=Drop)"
        }

        test("refuse every limit outside its bounds at once") {
            val invalid = shouldThrow<ValidationException> {
                options {
                    maxInFlight = 0
                    notificationBuffer = Limits.MAX_NOTIFICATION_BUFFER + 1
                    logRate = -1
                    archiveBytes = Limits.MAX_ARCHIVE_BYTES + 1
                }
            }
            invalid.report.errors.map { error -> error.code } shouldBe List(size = 4) { ViolationCodes.INVALID_LIMIT }
            options {
                maxInFlight = Limits.MAX_IN_FLIGHT
                logRate = Limits.MAX_LOG_RATE
            }.maxInFlight shouldBe Limits.MAX_IN_FLIGHT
        }

        test("refuse a change after they were built") {
            val builder = SessionOptionsBuilder()
            builder.build()
            shouldThrow<IllegalStateException> { builder.maxInFlight = 2 }
        }
    }

    context("the timeouts of a session") {
        test("take what the block declares") {
            val timeouts = options {
                timeouts {
                    handshake = 1.seconds
                    call = 2.seconds
                    start = 3.seconds
                    stop = 4.seconds
                    health = 5.seconds
                }
            }.timeouts
            timeouts.toString() shouldBe "Timeouts(handshake=1s, call=2s, start=3s, stop=4s, health=5s)"
            checkEquality(
                timeouts,
                options {
                    timeouts {
                        handshake = 1.seconds
                        call = 2.seconds
                        start = 3.seconds
                        stop = 4.seconds
                        health =
                            5.seconds
                    }
                }.timeouts,
                Timeouts.DEFAULT,
            )
        }

        test("refuse a timeout that is not positive or beyond the limit") {
            val invalid = shouldThrow<ValidationException> {
                options {
                    timeouts {
                        handshake = Duration.ZERO
                        call = Limits.MAX_TIMEOUT + 1.minutes
                        start = Duration.INFINITE
                        stop = (-1).seconds
                    }
                }
            }
            invalid.report.errors.map { error -> error.code } shouldBe List(size = 4) { ViolationCodes.INVALID_TIMEOUT }
        }
    }
})
