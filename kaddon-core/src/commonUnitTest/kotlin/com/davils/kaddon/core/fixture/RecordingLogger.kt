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

@file:OptIn(DavilsInternal::class)

package com.davils.kaddon.core.fixture

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.concurrency.Guard
import com.davils.kore.core.concurrency.guard
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.LoggerName
import com.davils.kore.kheck.record.LogEvent

internal class RecordingLogger private constructor(
    override val name: LoggerName,
    private val journal: Journal,
) : Logger {
    val records: List<LoggedRecord> get() = journal.records()

    constructor() : this(LoggerName.ROOT, Journal())

    override fun isEnabled(level: LogLevel): Boolean = true

    override fun emit(level: LogLevel, event: LogEvent) {
        journal.add(LoggedRecord(logger = name, level = level, event = event))
    }

    override fun child(name: String): Logger = RecordingLogger(this.name.child(name), journal)

    override fun toString(): String = "RecordingLogger(name=$name, records=${records.size})"

    private class Journal {
        private val guard: Guard = guard()
        private val kept: MutableList<LoggedRecord> = mutableListOf()

        fun add(record: LoggedRecord) {
            guard.locked { kept += record }
        }

        fun records(): List<LoggedRecord> = guard.locked { kept.immutableList() }
    }
}
