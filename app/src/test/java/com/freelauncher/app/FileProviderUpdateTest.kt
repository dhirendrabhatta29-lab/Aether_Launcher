package com.freelauncher.app

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.xmlpull.v1.XmlPullParser
import java.io.File

@RunWith(RobolectricTestRunner::class)
class FileProviderUpdateTest {

    @Test
    fun manifestAndPathsExposeCacheAndFilesRootsForUpdater() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authority = "${context.packageName}.fileprovider"
        val providerInfo = context.packageManager.resolveContentProvider(
            authority,
            PackageManager.GET_META_DATA
        )
        assertNotNull("Expected FileProvider for authority $authority", providerInfo)
        assertNotNull(providerInfo?.metaData)

        val pathsResId = providerInfo!!.metaData.getInt("android.support.FILE_PROVIDER_PATHS")
        assertEquals(R.xml.finder_file_paths, pathsResId)

        val entries = mutableListOf<Pair<String, String?>>()
        val parser = context.resources.getXml(pathsResId)
        try {
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name != "paths") {
                    entries.add(parser.name to parser.getAttributeValue(null, "path"))
                }
                eventType = parser.next()
            }
        } finally {
            parser.close()
        }

        assertTrue(
            "Expected <cache-path path=\".\" /> in finder_file_paths.xml, found $entries",
            entries.any { (tag, path) -> tag == "cache-path" && path == "." }
        )
        assertTrue(
            "Expected <files-path path=\".\" /> in finder_file_paths.xml, found $entries",
            entries.any { (tag, path) -> tag == "files-path" && path == "." }
        )

        if (File.separatorChar == '/') {
            val cacheApk = File(context.cacheDir, "aether-update.apk")
            cacheApk.writeText("dummy")
            try {
                val uri = FileProvider.getUriForFile(context, authority, cacheApk)
                assertEquals("content", uri.scheme)
                assertTrue(uri.toString().contains("aether-update.apk"))
            } finally {
                cacheApk.delete()
            }
        }
    }
}
