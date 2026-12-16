// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.data.remote

import org.myonionfamily.model.Relay
import org.myonionfamily.model.RelayResponse

/** Transport boundary: proxy routing can be introduced without changing storage or monitor policy. */
interface RelayGateway {
    fun search(query: String): RelayResponse
    fun family(relay: Relay): List<Relay>
    fun refresh(nodes: List<Relay>): List<Relay>
}
