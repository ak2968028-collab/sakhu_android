package com.sakhuwood.app

import com.sakhuwood.app.update.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    @Test
    fun comparesVersionCodeWhenPresent() {
        assertTrue(AppUpdater.isNewerVersion(remoteCode = 3, remoteName = "2.0.0", localCode = 2, localName = "2.0.0"))
        assertFalse(AppUpdater.isNewerVersion(remoteCode = 2, remoteName = "9.9.9", localCode = 2, localName = "2.0.0"))
        assertFalse(AppUpdater.isNewerVersion(remoteCode = 1, remoteName = "2.1.0", localCode = 2, localName = "2.0.0"))
    }

    @Test
    fun fallsBackToSemverWhenNoVersionCode() {
        assertTrue(AppUpdater.isNewerVersion(remoteCode = null, remoteName = "v2.1.0", localCode = 2, localName = "2.0.0"))
        assertTrue(AppUpdater.isNewerVersion(remoteCode = null, remoteName = "v2.10.0", localCode = 2, localName = "2.2.0"))
        assertFalse(AppUpdater.isNewerVersion(remoteCode = null, remoteName = "v2.0.0", localCode = 2, localName = "2.0.0"))
        assertFalse(AppUpdater.isNewerVersion(remoteCode = null, remoteName = "v1.9.9", localCode = 2, localName = "2.0.0"))
    }

    @Test
    fun parsesGithubReleaseAndVersionJson() {
        val release = """
            {
              "tag_name": "v2.1.0",
              "draft": false,
              "body": "Added shutter 3D view",
              "html_url": "https://github.com/ak2968028-collab/sakhu_android/releases/tag/v2.1.0",
              "assets": [
                {"name": "version.json", "browser_download_url": "https://example.com/version.json"},
                {"name": "SakhuWood-v2.1.0.apk", "browser_download_url": "https://example.com/SakhuWood-v2.1.0.apk"}
              ]
            }
        """.trimIndent()
        val versionJson = """{"versionCode": 3, "versionName": "2.1.0"}"""

        val info = AppUpdater.parseReleaseJson(release, versionJson)
        assertNotNull(info)
        assertEquals(3, info!!.versionCode)
        assertEquals("2.1.0", info.versionName)
        assertEquals("Added shutter 3D view", info.notes)
        assertEquals("https://example.com/SakhuWood-v2.1.0.apk", info.apkUrl)
    }

    @Test
    fun ignoresDraftOrReleasesWithoutApk() {
        assertNull(AppUpdater.parseReleaseJson("""{"tag_name":"v2.1.0","draft":true,"assets":[]}"""))
        assertNull(AppUpdater.parseReleaseJson("""{"tag_name":"v2.1.0","draft":false,"assets":[]}"""))
    }
}
