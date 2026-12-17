package com.mednotice.app.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class GitHubUpdateClient(
  private val releaseApiUrl: String = GitHubReleaseParser.LATEST_RELEASE_API_URL,
) {

  suspend fun fetchLatestRelease(installedVersionName: String): UpdateCheckResult =
    withContext(Dispatchers.IO) {
      var connection: HttpURLConnection? = null
      try {
        val url = URL(releaseApiUrl)
        connection = (url.openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = CONNECT_TIMEOUT_MS
          readTimeout = READ_TIMEOUT_MS
          instanceFollowRedirects = true
          setRequestProperty("Accept", "application/vnd.github+json")
          setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
          setRequestProperty("User-Agent", "MedNotice-Android/$installedVersionName")
        }

        val code = connection.responseCode
        when (code) {
          HttpURLConnection.HTTP_OK -> {
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val release = GitHubReleaseParser.parseLatestRelease(body)
              ?: return@withContext UpdateCheckResult.Error(
                "Could not read release details from GitHub."
              )
            if (SemanticVersion.isNewer(release.tagName, installedVersionName)) {
              UpdateCheckResult.UpdateAvailable(release)
            } else {
              UpdateCheckResult.UpToDate(latestTagName = release.tagName)
            }
          }
          HttpURLConnection.HTTP_NOT_FOUND -> {
            UpdateCheckResult.Error("No public GitHub release found yet.")
          }
          HttpURLConnection.HTTP_FORBIDDEN, 429 -> {
            UpdateCheckResult.Error("GitHub rate limit reached. Try again later.")
          }
          else -> {
            UpdateCheckResult.Error("GitHub returned HTTP $code.")
          }
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: IOException) {
        UpdateCheckResult.Error("Unable to reach GitHub. Check your internet connection.")
      } catch (_: Exception) {
        UpdateCheckResult.Error("Unable to check for updates right now.")
      } finally {
        connection?.disconnect()
      }
    }

  /**
   * Streams an APK asset from GitHub Releases into [destinationDir], following HTTPS redirects
   * safely and reporting live byte progress.
   */
  suspend fun downloadApk(
    downloadUrl: String,
    fileName: String,
    expectedSizeBytes: Long?,
    destinationDir: File,
    userAgentVersion: String,
    onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
  ): File = withContext(Dispatchers.IO) {
    if (!GitHubReleaseParser.isTrustedGitHubUrl(downloadUrl)) {
      throw IOException("Refusing to download APK from untrusted URL.")
    }
    if (!destinationDir.exists()) {
      destinationDir.mkdirs()
    }
    val safeName = sanitizeApkFileName(fileName)
    val targetFile = File(destinationDir, safeName)
    val partFile = File(destinationDir, "$safeName.part")

    // Remove older cached APKs for other versions before writing the new one
    destinationDir.listFiles()?.forEach { existing ->
      if (existing.name != safeName && existing.name != partFile.name) {
        existing.delete()
      }
    }

    if (targetFile.exists() && isValidApkFile(targetFile) &&
      (expectedSizeBytes == null || targetFile.length() == expectedSizeBytes)
    ) {
      onProgress(targetFile.length(), targetFile.length())
      return@withContext targetFile
    }

    partFile.delete()
    var currentUrl = downloadUrl
    var connection: HttpURLConnection? = null

    try {
      var redirects = 0
      while (true) {
        currentCoroutineContext().ensureActive()
        val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = CONNECT_TIMEOUT_MS
          readTimeout = DOWNLOAD_READ_TIMEOUT_MS
          instanceFollowRedirects = false
          setRequestProperty("Accept", "application/octet-stream")
          setRequestProperty("User-Agent", "MedNotice-Android/$userAgentVersion")
        }
        connection = conn
        val code = conn.responseCode
        if (code in REDIRECT_CODES) {
          val location = conn.getHeaderField("Location")?.trim().orEmpty()
          conn.disconnect()
          connection = null
          if (!location.startsWith("https://", ignoreCase = true)) {
            throw IOException("Blocked non-HTTPS redirect during update download.")
          }
          redirects++
          if (redirects > MAX_REDIRECTS) {
            throw IOException("Too many redirects while downloading update.")
          }
          currentUrl = location
          continue
        }
        if (code != HttpURLConnection.HTTP_OK) {
          throw IOException("Download failed with HTTP $code.")
        }

        val headerLength = conn.contentLengthLong.takeIf { it > 0L }
        val totalBytes = headerLength ?: expectedSizeBytes
        onProgress(0L, totalBytes)

        var downloaded = 0L
        var lastEmitAt = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_BYTES)

        conn.inputStream.use { input ->
          FileOutputStream(partFile).use { output ->
            while (true) {
              currentCoroutineContext().ensureActive()
              val read = input.read(buffer)
              if (read == -1) break
              output.write(buffer, 0, read)
              downloaded += read
              val now = System.currentTimeMillis()
              if (now - lastEmitAt >= PROGRESS_THROTTLE_MS ||
                (totalBytes != null && downloaded >= totalBytes)
              ) {
                lastEmitAt = now
                onProgress(downloaded, totalBytes)
              }
            }
            output.flush()
          }
        }
        break
      }

      if (!isValidApkFile(partFile)) {
        partFile.delete()
        throw IOException("Downloaded file is not a valid Android APK package.")
      }

      if (targetFile.exists()) {
        targetFile.delete()
      }
      if (!partFile.renameTo(targetFile)) {
        partFile.copyTo(targetFile, overwrite = true)
        partFile.delete()
      }

      onProgress(targetFile.length(), targetFile.length())
      targetFile
    } catch (ce: CancellationException) {
      partFile.delete()
      throw ce
    } catch (e: Exception) {
      partFile.delete()
      throw e
    } finally {
      connection?.disconnect()
    }
  }

  companion object {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val DOWNLOAD_READ_TIMEOUT_MS = 30_000
    private const val DEFAULT_BUFFER_BYTES = 16 * 1024
    private const val PROGRESS_THROTTLE_MS = 120L
    private const val MAX_REDIRECTS = 5
    private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

    fun sanitizeApkFileName(raw: String): String {
      val base = raw.substringAfterLast('/').substringAfterLast('\\')
      val filtered = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
        .trim('.')
        .ifBlank { "MedNotice-update.apk" }
      return if (filtered.endsWith(".apk", ignoreCase = true)) {
        filtered
      } else {
        "$filtered.apk"
      }
    }

    fun isValidApkFile(file: File): Boolean {
      if (!file.exists() || file.length() < 4L) return false
      return runCatching {
        file.inputStream().use { input ->
          val header = ByteArray(4)
          val count = input.read(header)
          count == 4 &&
            header[0] == 0x50.toByte() && // 'P'
            header[1] == 0x4B.toByte() && // 'K'
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
        }
      }.getOrDefault(false)
    }
  }
}
