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

package com.davils.kaddon.core.internal

import com.davils.kaddon.core.Limits
import com.davils.kore.core.naming.NameRule
import com.davils.kore.core.naming.nameRule

internal val DOTTED_NAME: NameRule = nameRule {
    segmentSeparator = '.'
    minSegments = 1
    isStrict = true
    maxLength = Limits.MAX_NAME_LENGTH
    example = "billing.routes"
}

internal const val DOTTED_NAME_MESSAGE: String = "must be lower-case labels of letters, digits and single dashes, " +
    "separated by dots, of at most ${Limits.MAX_NAME_LENGTH} characters, such as billing.routes"
