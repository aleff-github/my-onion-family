// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.myonionfamily.model.AppLanguage
import org.myonionfamily.monitor.inLanguage
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35])
class ResourceSafetyTest {
    @Test fun chartIntervalUsesSingularAndPluralInBothTranslations() {
        val context = RuntimeEnvironment.getApplication()
        val english = context.inLanguage(AppLanguage.ENGLISH).resources
        val italian = context.inLanguage(AppLanguage.ITALIAN).resources
        assertEquals("Sample interval: 1 hour", english.getQuantityString(R.plurals.sample_interval, 1, "1"))
        assertEquals("Sample interval: 2 hours", english.getQuantityString(R.plurals.sample_interval, 2, "2"))
        assertEquals("Intervallo dei campioni: 1 ora", italian.getQuantityString(R.plurals.sample_interval, 1, "1"))
        assertEquals("Intervallo dei campioni: 0,5 ore", italian.getQuantityString(R.plurals.sample_interval, 2, "0,5"))
    }
}
