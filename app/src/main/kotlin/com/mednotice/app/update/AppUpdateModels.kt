package com.mednotice.app.update

import java.util.Locale

data class AppUpdateInfo(
  val tagName: String,
  val versionDisplay: String,
  val releaseTitle: String,
  val releaseNotes: String,
  val releaseUrl: String,
  val apkDownloadUrl: String?,
  val apkFileName: String?,
  val apkSizeBytes: Long?,
  val publishedAtIso: String?,
) {
  val formattedSize: String?
    get() = apkSizeBytes?.takeIf { it > 0L }?.let(::formatByteSize)
}

sealed interface UpdateCheckResult {
  data class UpdateAvailable(val update: AppUpdateInfo) : UpdateCheckResult
  data class UpToDate(val latestTagName: String?) : UpdateCheckResult
  data class Error(val message: String) : UpdateCheckResult
}

sealed interface UpdateDownloadState {
  data object Idle : UpdateDownloadState
  data class Downloading(
    val downloadedBytes: Long,
    val totalBytes: Long?,
  ) : UpdateDownloadState {
    val progressFraction: Float?
      get() = totalBytes?.takeIf { it > 0L }?.let { total ->
        (downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
      }
  }

  data class ReadyToInstall(
    val filePath: String,
    val fileName: String,
  ) : UpdateDownloadState

  data class NeedsInstallPermission(
    val filePath: String,
    val fileName: String,
  ) : UpdateDownloadState

  data class Failed(val message: String) : UpdateDownloadState
}

data class AppUpdateUiState(
  val currentVersionName: String,
  val availableUpdate: AppUpdateInfo? = null,
  val isBannerDismissed: Boolean = false,
  val isChecking: Boolean = false,
  val lastCheckedAtMillis: Long? = null,
  val lastCheckError: String? = null,
  val autoCheckEnabled: Boolean = true,
  val downloadState: UpdateDownloadState = UpdateDownloadState.Idle,
) {
  val showBanner: Boolean
    get() = availableUpdate != null && (
      !isBannerDismissed ||
        downloadState is UpdateDownloadState.Downloading ||
        downloadState is UpdateDownloadState.ReadyToInstall ||
        downloadState is UpdateDownloadState.NeedsInstallPermission
      )
}

/**
 * Semantic version parser/comparator that normalizes trailing zeros so
 * app versionName "1.7" matches GitHub tag "v1.7.0", while "v1.7.1" and "v1.10.0"
 * sort strictly newer than "1.7" and "1.9".
 */
data class SemanticVersion(
  val parts: List<Int>,
  val preRelease: String? = null,
) : Comparable<SemanticVersion> {

  override fun compareTo(other: SemanticVersion): Int {
    val maxLen = maxOf(parts.size, other.parts.size)
    for (i in 0 until maxLen) {
      val a = parts.getOrElse(i) { 0 }
      val b = other.parts.getOrElse(i) { 0 }
      if (a != b) return a.compareTo(b)
    }
    return when {
      preRelease == null && other.preRelease == null -> 0
      preRelease == null -> 1 // stable > prerelease
      other.preRelease == null -> -1 // prerelease < stable
      else -> preRelease.compareTo(other.preRelease, ignoreCase = true)
    }
  }

  companion object {
    fun parse(raw: String): SemanticVersion? {
      val cleaned = raw.trim()
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('+')
        .trim()
      if (cleaned.isEmpty()) return null

      val dashIndex = cleaned.indexOf('-')
      val corePart = if (dashIndex >= 0) cleaned.substring(0, dashIndex) else cleaned
      val prePart = if (dashIndex >= 0) cleaned.substring(dashIndex + 1).ifBlank { null } else null

      val segments = corePart.split('.').map { token ->
        token.toIntOrNull() ?: return null
      }
      if (segments.isEmpty()) return null
      return SemanticVersion(parts = segments, preRelease = prePart)
    }

    fun isNewer(candidateTag: String, installedVersion: String): Boolean {
      val candidate = parse(candidateTag) ?: return false
      val installed = parse(installedVersion) ?: return false
      return candidate > installed
    }
  }
}

object GitHubReleaseParser {
  const val DEFAULT_OWNER = "passimeow"
  const val DEFAULT_REPO = "med-notice"
  const val LATEST_RELEASE_API_URL =
    "https://api.github.com/repos/$DEFAULT_OWNER/$DEFAULT_REPO/releases/latest"
  const val RELEASES_PAGE_URL =
    "https://github.com/$DEFAULT_OWNER/$DEFAULT_REPO/releases"

  private val ALLOWED_RELEASE_HOST_PREFIXES = listOf(
    "https://github.com/",
    "https://objects.githubusercontent.com/",
    "https://release-assets.githubusercontent.com/",
  )

  fun parseLatestRelease(jsonBody: String): AppUpdateInfo? {
    val root = runCatching { SimpleJson.parseObject(jsonBody) }.getOrNull() ?: return null
    val isDraft = root["draft"] as? Boolean ?: false
    val isPrerelease = root["prerelease"] as? Boolean ?: false
    if (isDraft || isPrerelease) return null

    val tagName = (root["tag_name"] as? String)?.trim().orEmpty()
    if (tagName.isEmpty() || SemanticVersion.parse(tagName) == null) return null

    val versionDisplay = tagName.removePrefix("v").removePrefix("V")
    val releaseTitle = (root["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
      ?: "Med Notice $tagName"
    val releaseNotes = (root["body"] as? String)?.replace("\r\n", "\n")?.trim().orEmpty()
    val rawHtmlUrl = (root["html_url"] as? String)?.trim().orEmpty()
    val safeReleaseUrl = rawHtmlUrl.takeIf(::isTrustedGitHubUrl)
      ?: "$RELEASES_PAGE_URL/tag/$tagName"
    val publishedAt = (root["published_at"] as? String)?.trim()?.ifBlank { null }

    val apkAsset = pickBestApkAsset(root["assets"])
    return AppUpdateInfo(
      tagName = tagName,
      versionDisplay = versionDisplay,
      releaseTitle = releaseTitle,
      releaseNotes = releaseNotes,
      releaseUrl = safeReleaseUrl,
      apkDownloadUrl = apkAsset?.downloadUrl,
      apkFileName = apkAsset?.name,
      apkSizeBytes = apkAsset?.sizeBytes,
      publishedAtIso = publishedAt,
    )
  }

  fun isTrustedGitHubUrl(url: String): Boolean =
    ALLOWED_RELEASE_HOST_PREFIXES.any { prefix -> url.startsWith(prefix, ignoreCase = true) }

  private data class ParsedApkAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long?,
  )

  private fun pickBestApkAsset(assetsField: Any?): ParsedApkAsset? {
    val assets = assetsField as? List<*> ?: return null
    val candidates = assets.mapNotNull { item ->
      @Suppress("UNCHECKED_CAST")
      val obj = item as? Map<String, Any?> ?: return@mapNotNull null
      val name = (obj["name"] as? String)?.trim().orEmpty()
      val url = (obj["browser_download_url"] as? String)?.trim().orEmpty()
      if (!name.endsWith(".apk", ignoreCase = true) || !isTrustedGitHubUrl(url)) {
        return@mapNotNull null
      }
      val sizeBytes = (obj["size"] as? Number)?.toLong()?.takeIf { it > 0L }
      ParsedApkAsset(name = name, downloadUrl = url, sizeBytes = sizeBytes)
    }
    return candidates.firstOrNull { it.name.contains("mednotice", ignoreCase = true) }
      ?: candidates.firstOrNull()
  }
}

fun formatByteSize(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
  val mb = kb / 1024.0
  return String.format(Locale.US, "%.1f MB", mb)
}
