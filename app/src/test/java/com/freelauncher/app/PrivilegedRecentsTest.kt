package com.freelauncher.app

import com.freelauncher.app.data.service.PrivilegedRecentsManager
import org.junit.Assert.assertEquals
import org.junit.Test

class PrivilegedRecentsTest {

    @Test
    fun `parseDumpsysRecents extracts tasks in order and excludes launcher and systemui`() {
        val sample = """
            ACTIVITY MANAGER RECENT TASKS (dumpsys activity recents)
              * Recent #0: Task{abc #101 type=standard A=10123:com.aether.launcher U=0}
                realActivity=com.aether.launcher/com.freelauncher.app.MainActivity
              * Recent #1: Task{def #205 type=standard A=10200:com.whatsapp U=0}
                realActivity=com.whatsapp/.Main
              * Recent #2: Task{ghi #206 type=standard A=1000:com.android.systemui U=0}
                realActivity=com.android.systemui/.recents.RecentsActivity
              * Recent #3: Task{jkl #207 type=standard A=10300:com.android.chrome U=0}
                origActivity=com.android.chrome/com.google.android.apps.chrome.Main
        """.trimIndent()

        val parsed = PrivilegedRecentsManager.parseDumpsysRecents(sample)
        assertEquals(2, parsed.size)
        assertEquals(205, parsed[0].taskId)
        assertEquals("com.whatsapp", parsed[0].packageName)
        assertEquals("com.whatsapp/.Main", parsed[0].componentName)
        assertEquals(207, parsed[1].taskId)
        assertEquals("com.android.chrome", parsed[1].packageName)
    }
}
