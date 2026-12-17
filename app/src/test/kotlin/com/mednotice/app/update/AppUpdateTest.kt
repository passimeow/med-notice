package com.mednotice.app.update

import com.mednotice.app.ui.components.formatReleaseNotesForDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {

  @Test
  fun semanticVersionNormalizesTrailingZeros() {
    assertFalse(SemanticVersion.isNewer(candidateTag = "v1.7.0", installedVersion = "1.7"))
    assertFalse(SemanticVersion.isNewer(candidateTag = "1.7.0", installedVersion = "v1.7"))
    assertFalse(SemanticVersion.isNewer(candidateTag = "v1.6.0", installedVersion = "1.7"))
    assertTrue(SemanticVersion.isNewer(candidateTag = "v1.7.1", installedVersion = "1.7"))
    assertTrue(SemanticVersion.isNewer(candidateTag = "v1.8.0", installedVersion = "1.7"))
    assertTrue(SemanticVersion.isNewer(candidateTag = "v1.10.0", installedVersion = "1.9.5"))
    assertTrue(SemanticVersion.isNewer(candidateTag = "v2.0.0", installedVersion = "1.99.9"))
  }

  @Test
  fun semanticVersionHandlesPrereleases() {
    assertTrue(SemanticVersion.isNewer(candidateTag = "v1.8.0", installedVersion = "1.8.0-beta.1"))
    assertFalse(SemanticVersion.isNewer(candidateTag = "v1.8.0-beta.1", installedVersion = "1.8.0"))
    assertTrue(SemanticVersion.isNewer(candidateTag = "v1.8.0-rc.1", installedVersion = "1.7"))
    assertNull(SemanticVersion.parse("not-a-version"))
  }

  @Test
  fun parsesGitHubLatestReleaseAndSelectsMedNoticeApk() {
    val sampleJson = """
      {
        "tag_name": "v1.8.0",
        "name": "Med Notice v1.8.0 \u2014 GitHub Updates",
        "draft": false,
        "prerelease": false,
        "published_at": "2026-12-17T01:00:00Z",
        "html_url": "https://github.com/passimeow/med-notice/releases/tag/v1.8.0",
        "body": "## What's New\r\n- **GitHub Update Alerts**\r\n- Direct APK installer",
        "assets": [
          {
            "name": "checksums.txt",
            "size": 128,
            "browser_download_url": "https://github.com/passimeow/med-notice/releases/download/v1.8.0/checksums.txt"
          },
          {
            "name": "MedNotice-v1.8-debug.apk",
            "size": 19922944,
            "browser_download_url": "https://github.com/passimeow/med-notice/releases/download/v1.8.0/MedNotice-v1.8-debug.apk"
          }
        ]
      }
    """.trimIndent()

    val info = GitHubReleaseParser.parseLatestRelease(sampleJson)
    assertNotNull(info)
    info!!
    assertEquals("v1.8.0", info.tagName)
    assertEquals("1.8.0", info.versionDisplay)
    assertEquals("Med Notice v1.8.0 — GitHub Updates", info.releaseTitle)
    assertEquals("MedNotice-v1.8-debug.apk", info.apkFileName)
    assertEquals(19922944L, info.apkSizeBytes)
    assertEquals("19.0 MB", info.formattedSize)
    assertEquals(
      "https://github.com/passimeow/med-notice/releases/download/v1.8.0/MedNotice-v1.8-debug.apk",
      info.apkDownloadUrl,
    )
    assertEquals(
      "What's New\n• GitHub Update Alerts\n• Direct APK installer",
      formatReleaseNotesForDisplay(info.releaseNotes),
    )
  }

  @Test
  fun ignoresDraftPrereleaseAndUntrustedApkUrls() {
    val draftJson = """
      {
        "tag_name": "v1.9.0",
        "draft": true,
        "prerelease": false,
        "html_url": "https://github.com/passimeow/med-notice/releases/tag/v1.9.0",
        "assets": []
      }
    """.trimIndent()
    assertNull(GitHubReleaseParser.parseLatestRelease(draftJson))

    val prereleaseJson = """
      {
        "tag_name": "v1.9.0-beta.1",
        "draft": false,
        "prerelease": true,
        "html_url": "https://github.com/passimeow/med-notice/releases/tag/v1.9.0-beta.1",
        "assets": []
      }
    """.trimIndent()
    assertNull(GitHubReleaseParser.parseLatestRelease(prereleaseJson))

    val untrustedAssetJson = """
      {
        "tag_name": "v1.9.0",
        "draft": false,
        "prerelease": false,
        "html_url": "https://evil.example/release",
        "assets": [
          {
            "name": "MedNotice-v1.9-debug.apk",
            "size": 1000,
            "browser_download_url": "https://evil.example/MedNotice.apk"
          }
        ]
      }
    """.trimIndent()
    val parsed = GitHubReleaseParser.parseLatestRelease(untrustedAssetJson)
    assertNotNull(parsed)
    assertNull(parsed!!.apkDownloadUrl)
    assertTrue(parsed.releaseUrl.startsWith("https://github.com/passimeow/med-notice/releases"))
  }

  @Test
  fun sanitizesApkFileNamesAndFormatsSizes() {
    assertEquals(
      "MedNotice-v1.8-debug.apk",
      GitHubUpdateClient.sanitizeApkFileName("../../MedNotice-v1.8-debug.apk"),
    )
    assertEquals(
      "weird_name.apk",
      GitHubUpdateClient.sanitizeApkFileName("weird name"),
    )
    assertEquals("512 B", formatByteSize(512L))
    assertEquals("256 KB", formatByteSize(256L * 1024L))
    assertEquals("18.9 MB", formatByteSize(19_819_144L))
  }

  @Test
  fun bannerRemainsVisibleDuringActiveDownloadEvenIfDismissed() {
    val update = AppUpdateInfo(
      tagName = "v1.8.0",
      versionDisplay = "1.8.0",
      releaseTitle = "Med Notice v1.8.0",
      releaseNotes = "",
      releaseUrl = "https://github.com/passimeow/med-notice/releases/tag/v1.8.0",
      apkDownloadUrl = null,
      apkFileName = null,
      apkSizeBytes = null,
      publishedAtIso = null,
    )

    val dismissedIdle = AppUpdateUiState(
      currentVersionName = "1.7",
      availableUpdate = update,
      isBannerDismissed = true,
      downloadState = UpdateDownloadState.Idle,
    )
    assertFalse(dismissedIdle.showBanner)

    val dismissedDownloading = dismissedIdle.copy(
      downloadState = UpdateDownloadState.Downloading(downloadedBytes = 100L, totalBytes = 1000L),
    )
    assertTrue(dismissedDownloading.showBanner)
  }
}
