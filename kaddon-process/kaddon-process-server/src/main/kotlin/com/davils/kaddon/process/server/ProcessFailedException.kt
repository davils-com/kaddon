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

package com.davils.kaddon.process.server

/**
 * The failure a proxy addon reports to its host when the process of its addon was lost: it fails the scope of the
 * proxy addon, so the host publishes [com.davils.kaddon.core.addon.AddonEvent.Failed] with this class as the cause and
 * hands it to its failure handler. The message is constant; [failure] tells why.
 *
 * @property failure why the process was lost.
 * @since 1.0.0
 */
public class ProcessFailedException internal constructor(public val failure: ProcessFailure) :
    IllegalStateException("The process of an addon was lost")
