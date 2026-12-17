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

package com.davils.kaddon.remote.internal

import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private val WINDOW = 1.seconds

internal class LogGate(private val rate: Int, private val timeSource: TimeSource.WithComparableMarks) {
    private var windowStart = timeSource.markNow()
    private var admitted: Long = 0L

    fun admit(): Boolean {
        if (windowStart.elapsedNow() >= WINDOW) {
            windowStart = timeSource.markNow()
            admitted = 0L
        }
        admitted += 1
        return admitted <= rate
    }
}
