// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data

import org.myonionfamily.data.local.RelayStorage
import org.myonionfamily.data.remote.RelayGateway
import org.myonionfamily.model.Relay
import org.myonionfamily.model.RelayIdentity
import org.myonionfamily.model.mergeRelays
import java.io.IOException

class StorageException(cause: Exception) : IOException("Local storage unavailable", cause)

/** Called serially on an IO dispatcher. Publish a new snapshot only after a successful save. */
class RelayRepository(private val store: RelayStorage, private val api: RelayGateway) {
    private var nodes: List<Relay> = emptyList()
    private var loaded = false

    fun load(): List<Relay> = storage {
        mergeRelays(emptyList(), store.load()).also { nodes = it; loaded = true }
    }

    fun search(query: String) = api.search(query)
    fun family(relay: Relay) = api.family(relay)
    fun add(incoming: List<Relay>) = persist(mergeRelays(nodes, incoming))
    fun remove(relay: Relay) = persist(nodes.filterNot {
        it.fingerprint == RelayIdentity.fingerprint(relay.fingerprint)
    })

    fun refresh(): List<Relay> {
        check(loaded)
        return persist(api.refresh(nodes))
    }

    private fun persist(updated: List<Relay>): List<Relay> {
        check(loaded) { "Load storage before modifying it" }
        return storage { store.save(updated); nodes = updated; nodes }
    }

    private inline fun <T> storage(block: () -> T): T = try { block() }
    catch (e: Exception) { throw StorageException(e) }
}
