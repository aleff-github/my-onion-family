// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import java.time.Instant
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.myonionfamily.model.GraphHistory
import org.myonionfamily.model.SeriesSummary
import org.myonionfamily.model.summarize

/** Optional local JVM probe, not an Android frame-time or battery benchmark. */
class SummaryBenchmarkTest {
    @Test fun summaryCost() {
        assumeTrue(System.getenv("HARDENING_BENCHMARK") == "1")
        val bean = Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null)
        val type = Class.forName("com.sun.management.ThreadMXBean")
        type.getMethod("setThreadAllocatedMemoryEnabled", Boolean::class.javaPrimitiveType).invoke(bean, true)
        val allocated = type.getMethod("getThreadAllocatedBytes", Long::class.javaPrimitiveType)
        fun bytes() = allocated.invoke(bean, Thread.currentThread().id) as Long
        for (size in listOf(1000, 10000)) {
            val first = Instant.parse("2026-01-01T00:00:00Z")
            val graph = GraphHistory(first.toString().replace('T', ' ').removeSuffix("Z"), first.plusSeconds((size - 1) * 60L).toString().replace('T', ' ').removeSuffix("Z"),
                60, 2.5, List(size) { if (it % 7 == 0) null else it % 1000 })
            repeat(300) { sink = summarize(graph, true) }
            val times = mutableListOf<Long>()
            val allocations = mutableListOf<Long>()
            repeat(7) {
                val bytes = bytes()
                val start = System.nanoTime()
                repeat(100) { sink = summarize(graph, true) }
                times += (System.nanoTime() - start) / 100
                allocations += (bytes() - bytes) / 100
            }
            println("SUMMARY size=$size median_ns=${times.sorted()[3]} median_bytes=${allocations.sorted()[3]}")
        }
    }
    companion object { @Volatile private var sink: SeriesSummary? = null }
}
