package cn.aust.mytimetable

import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {
    @Test
    fun parsesRepositoryVersionJsonAndMatchesCurrentRelease() {
        val repoJson = File("../version.json").takeIf { it.exists() }
            ?: File("version.json")
        assertTrue("version.json must exist at repository root", repoJson.exists())

        val info = AppUpdateChecker.parseVersionManifest(repoJson.readText(Charsets.UTF_8))
        assertEquals(29, info.versionCode)
        assertEquals("2.1.0", info.versionName)
        assertEquals("2.1.0-beta.5", info.displayVersionName)
        assertTrue(info.isPrerelease)
        assertFalse(info.isNewerThan(29, "2.1.0"))
        assertTrue(info.isNewerThan(25, "2.1.0"))
        assertTrue(info.isNewerThan(24, "2.0.4"))
        assertTrue(info.isNewerThan(23, "2.0.3"))
        // Prerelease updates must never be mandatory so users can freely opt out.
        assertFalse(info.isMandatoryFor(22))
        assertFalse(info.isMandatoryFor(23))
        assertFalse(info.isMandatoryFor(24))
        assertFalse(info.isMandatoryFor(25))
        assertTrue(info.primaryDownloadUrl.startsWith("https://"))
        assertTrue(info.primaryDownloadUrl.contains("v2.1.0-beta.5"))
        assertEquals("2.0.4", info.rollbackVersionName)
        assertTrue(info.rollbackDownloadUrl.contains("v2.0.4"))
    }

    @Test
    fun comparesSemVerAndVersionCodeAccurately() {
        assertTrue(AppUpdateChecker.compareSemVer("v2.0.4", "2.0.3") > 0)
        assertTrue(AppUpdateChecker.compareSemVer("2.1.0", "2.0.9") > 0)
        assertEquals(0, AppUpdateChecker.compareSemVer("v2.0.3-debug", "2.0.3"))
        assertTrue(AppUpdateChecker.compareSemVer("2.0.2", "2.0.3") < 0)
    }

    @Test
    fun parsesGithubLatestReleaseAndBuildsMirrorLink() {
        val sampleApi = """
            {
              "tag_name": "v2.0.4",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/c55108504-1248/aust-timetable-android/releases/tag/v2.0.4",
              "body": "### 安理课表 v2.0.4\r\n- **修复问题**：优化网络重连\r\n- SHA-256：`ABCDEF`",
              "assets": [
                {
                  "name": "aust-timetable-latest.apk",
                  "size": 8640000,
                  "browser_download_url": "https://github.com/c55108504-1248/aust-timetable-android/releases/download/v2.0.4/aust-timetable-latest.apk"
                },
                {
                  "name": "aust-timetable-v2.0.4.apk",
                  "size": 8637957,
                  "browser_download_url": "https://github.com/c55108504-1248/aust-timetable-android/releases/download/v2.0.4/aust-timetable-v2.0.4.apk"
                }
              ]
            }
        """.trimIndent()

        val info = AppUpdateChecker.parseGithubLatestRelease(sampleApi)
        assertEquals("2.0.4", info.versionName)
        assertEquals("8.24 MB", info.apkSizeText)
        assertEquals(
            "https://gh-proxy.com/https://github.com/c55108504-1248/aust-timetable-android/releases/download/v2.0.4/aust-timetable-v2.0.4.apk",
            info.primaryDownloadUrl,
        )
        assertTrue(info.changelog.contains("修复问题：优化网络重连"))
        assertFalse(info.changelog.contains("SHA-256"))
    }

    @Test
    fun fallsBackAcrossMirrorsAndCatchesFresherGithubReleaseWhenCdnStale() {
        val staleManifest = """
            {
              "versionCode": 23,
              "versionName": "2.0.3",
              "changelog": "old cached manifest"
            }
        """.trimIndent()
        val freshRelease = """
            {
              "tag_name": "v2.0.4",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/c55108504-1248/aust-timetable-android/releases/tag/v2.0.4",
              "body": "- 新增功能测试",
              "assets": []
            }
        """.trimIndent()

        val outcome = AppUpdateChecker.check(
            localVersionCode = 23,
            localVersionName = "2.0.3",
            transport = { url, _ ->
                when {
                    url.contains("gh-proxy.com") -> throw IOException("timeout")
                    url.contains("ghfast.top") -> staleManifest
                    url.contains("api.github.com") -> freshRelease
                    else -> throw IOException("unreachable")
                }
            },
        )
        assertTrue(outcome is UpdateCheckOutcome.UpdateAvailable)
        assertEquals("2.0.4", (outcome as UpdateCheckOutcome.UpdateAvailable).info.versionName)
    }

    @Test
    fun succeedsViaDomesticManifestEvenWhenGithubApiIsBlocked() {
        val freshManifest = """
            {
              "versionCode": 24,
              "versionName": "2.0.4",
              "minSupportedCode": 24,
              "changelog": "国内镜像更新测试"
            }
        """.trimIndent()

        val outcome = AppUpdateChecker.check(
            localVersionCode = 23,
            localVersionName = "2.0.3",
            transport = { url, _ ->
                if (url.contains("testingcf.jsdelivr.net")) freshManifest
                else throw IOException("blocked")
            },
        )
        assertTrue(outcome is UpdateCheckOutcome.UpdateAvailable)
        val info = (outcome as UpdateCheckOutcome.UpdateAvailable).info
        assertEquals("2.0.4", info.versionName)
        assertTrue(info.isMandatoryFor(23))
    }
}
