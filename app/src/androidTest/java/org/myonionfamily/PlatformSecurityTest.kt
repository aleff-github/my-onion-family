// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

class PlatformSecurityTest {
    @Test fun mergedManifestExposesOnlyLauncherAndPermissionGuardedAndroidComponents() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager.getPackageInfo(context.packageName,
            PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or PackageManager.GET_PROVIDERS or
                PackageManager.GET_RECEIVERS or PackageManager.GET_PERMISSIONS)
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC)
        assertEquals(listOf(MainActivity::class.java.name), info.activities.orEmpty().filter { it.exported }.map { it.name })
        assertTrue(info.providers.orEmpty().all { !it.exported })
        assertTrue(info.services.orEmpty().filter { it.exported }.all { it.permission == "android.permission.BIND_JOB_SERVICE" })
        assertTrue(info.receivers.orEmpty().filter { it.exported }.all { it.permission == "android.permission.DUMP" })
        assertFalse("android.permission.FOREGROUND_SERVICE" in info.requestedPermissions.orEmpty())
        assertTrue(info.services.orEmpty().none { it.name == "androidx.work.impl.foreground.SystemForegroundService" })
    }
}
