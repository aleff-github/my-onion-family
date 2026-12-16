// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

/** JUnit's Java ThrowingRunnable cannot call suspend functions. */
suspend fun <T : Throwable> assertSuspendThrows(type: Class<T>, block: suspend () -> Unit) {
    try { block() } catch (error: Throwable) {
        if (type.isInstance(error)) return
        throw AssertionError("Expected ${type.simpleName}, got ${error.javaClass.simpleName}", error)
    }
    throw AssertionError("Expected ${type.simpleName}")
}
