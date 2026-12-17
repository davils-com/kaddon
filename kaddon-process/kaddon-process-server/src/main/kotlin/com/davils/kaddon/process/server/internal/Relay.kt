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

package com.davils.kaddon.process.server.internal

import com.davils.kaddon.remote.session.ServerSession
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

internal class Relay {
    private val lock: ReentrantLock = ReentrantLock()
    private var followers: List<Follower<*>> = emptyList()
    private var current: ServerSession? = null
    private var isEnded: Boolean = false

    fun opened(session: ServerSession) {
        lock.withLock {
            if (isEnded) return
            current = session
            followers.forEach { follower -> follower.follow(session) }
        }
    }

    fun join(follower: Follower<*>) {
        lock.withLock {
            if (isEnded) return follower.end()
            followers = followers + follower
            current?.let(follower::follow)
        }
    }

    fun leave(follower: Follower<*>) {
        lock.withLock { followers = followers - follower }
    }

    fun end() {
        lock.withLock {
            isEnded = true
            followers.forEach { follower -> follower.end() }
            followers = emptyList()
        }
    }
}
