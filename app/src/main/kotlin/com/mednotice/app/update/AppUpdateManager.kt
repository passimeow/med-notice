package com.mednotice.app.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.mednotice.app.notifications.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class UpdateCheckSource {
  MANUAL,
  APP_LAUNCH,
  BACKGROUND,
}

class AppUpdateManager(
  private val context: Context,
  private val notificationHelper: NotificationHelper,
  private val client: GitHubUpdateClient = GitHubUpdateClient(),
  private val prefs: UpdatePreferences = UpdatePreferences(context),
  private val scheduler: UpdateCheckScheduler = UpdateCheckScheduler(context),
) {
  private val appContext = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  val installedVersionName: String = readInstalledVersionName(appContext)
  private val updatesDir: File = File(appContext.cacheDir, UPDATES_CACHE_SUBDIR)

  private val _uiState = MutableStateFlow(loadInitialUiState())
  val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

  private var downloadJob: Job? = null

  private fun loadInitialUiState(): AppUpdateUiState {
    val cached = prefs.readCachedUpdate()
    val validUpdate = cached?.takeIf { SemanticVersion.isNewer(it.tagName, installedVersionName) }
    if (cached != null && validUpdate == null) {
      // User already updated to this version or newer — clear stale cache & downloaded APK.
      prefs.saveCachedUpdate(null)
      prefs.dismissedBannerTag = null
      clearDownloadedApks()
    }
    val readyDownload = validUpdate?.let(::findDownloadedApkState)
    return AppUpdateUiState(
      currentVersionName = installedVersionName,
      availableUpdate = validUpdate,
      isBannerDismissed = validUpdate != null && prefs.dismissedBannerTag == validUpdate.tagName,
      isChecking = false,
      lastCheckedAtMillis = prefs.lastCheckedAtMillis,
      lastCheckError = null,
      autoCheckEnabled = prefs.autoCheckEnabled,
      downloadState = readyDownload ?: UpdateDownloadState.Idle,
    )
  }

  fun ensureBackgroundScheduleSynced(forceReschedule: Boolean = false) {
    if (prefs.autoCheckEnabled) {
      scheduler.scheduleDailyCheck(replaceExisting = forceReschedule)
    } else {
      scheduler.cancelDailyCheck()
    }
  }

  fun setAutoCheckEnabled(enabled: Boolean) {
    prefs.autoCheckEnabled = enabled
    if (enabled) {
      scheduler.scheduleDailyCheck()
    } else {
      scheduler.cancelDailyCheck()
    }
    _uiState.update { it.copy(autoCheckEnabled = enabled) }
  }

  fun dismissBannerForCurrentUpdate() {
    val tag = _uiState.value.availableUpdate?.tagName ?: return
    prefs.dismissedBannerTag = tag
    _uiState.update { it.copy(isBannerDismissed = true) }
  }

  fun checkForUpdatesIfStale() {
    if (!prefs.autoCheckEnabled) return
    val lastChecked = prefs.lastCheckedAtMillis
    val now = System.currentTimeMillis()
    if (lastChecked != null && now - lastChecked < FOREGROUND_THROTTLE_MS) {
      return
    }
    scope.launch {
      checkForUpdates(UpdateCheckSource.APP_LAUNCH)
    }
  }

  fun checkForUpdatesManual() {
    scope.launch {
      checkForUpdates(UpdateCheckSource.MANUAL)
    }
  }

  suspend fun checkForUpdates(source: UpdateCheckSource): UpdateCheckResult {
    if (_uiState.value.isChecking) {
      val current = _uiState.value.availableUpdate
      return if (current != null) {
        UpdateCheckResult.UpdateAvailable(current)
      } else {
        UpdateCheckResult.UpToDate(null)
      }
    }

    _uiState.update {
      it.copy(
        isChecking = true,
        lastCheckError = if (source == UpdateCheckSource.MANUAL) null else it.lastCheckError,
      )
    }

    val result = client.fetchLatestRelease(installedVersionName)
    val now = System.currentTimeMillis()

    when (result) {
      is UpdateCheckResult.UpdateAvailable -> {
        val update = result.update
        prefs.lastCheckedAtMillis = now
        prefs.saveCachedUpdate(update)
        val isNewTag = prefs.dismissedBannerTag != update.tagName
        val existingApkState = findDownloadedApkState(update)

        _uiState.update { state ->
          val preserveDownload = state.downloadState is UpdateDownloadState.Downloading
          state.copy(
            availableUpdate = update,
            isBannerDismissed = !isNewTag,
            isChecking = false,
            lastCheckedAtMillis = now,
            lastCheckError = null,
            downloadState = if (preserveDownload) {
              state.downloadState
            } else {
              existingApkState ?: UpdateDownloadState.Idle
            },
          )
        }

        if (source == UpdateCheckSource.BACKGROUND && prefs.lastNotifiedTag != update.tagName) {
          notificationHelper.showAppUpdateAvailable(update)
          prefs.lastNotifiedTag = update.tagName
        }
      }

      is UpdateCheckResult.UpToDate -> {
        prefs.lastCheckedAtMillis = now
        prefs.saveCachedUpdate(null)
        prefs.dismissedBannerTag = null
        clearDownloadedApks()
        notificationHelper.cancelUpdateNotification()
        _uiState.update {
          it.copy(
            availableUpdate = null,
            isBannerDismissed = false,
            isChecking = false,
            lastCheckedAtMillis = now,
            lastCheckError = null,
            downloadState = UpdateDownloadState.Idle,
          )
        }
      }

      is UpdateCheckResult.Error -> {
        _uiState.update {
          it.copy(
            isChecking = false,
            lastCheckError = if (source == UpdateCheckSource.MANUAL) result.message else null,
          )
        }
      }
    }

    return result
  }

  fun startDownloadAndInstall() {
    val update = _uiState.value.availableUpdate ?: return
    val apkUrl = update.apkDownloadUrl
    if (apkUrl.isNullOrBlank()) {
      openReleasePageInBrowser(update.releaseUrl)
      return
    }

    if (downloadJob?.isActive == true) return
    val fileName = update.apkFileName ?: "MedNotice-${update.tagName}.apk"

    downloadJob = scope.launch {
      _uiState.update {
        it.copy(
          downloadState = UpdateDownloadState.Downloading(
            downloadedBytes = 0L,
            totalBytes = update.apkSizeBytes,
          ),
        )
      }
      try {
        val apkFile = client.downloadApk(
          downloadUrl = apkUrl,
          fileName = fileName,
          expectedSizeBytes = update.apkSizeBytes,
          destinationDir = updatesDir,
          userAgentVersion = installedVersionName,
          onProgress = { downloaded, total ->
            _uiState.update {
              it.copy(
                downloadState = UpdateDownloadState.Downloading(
                  downloadedBytes = downloaded,
                  totalBytes = total,
                ),
              )
            }
          },
        )
        launchInstallerOrRequestPermission(apkFile)
      } catch (_: CancellationException) {
        _uiState.update { it.copy(downloadState = UpdateDownloadState.Idle) }
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            downloadState = UpdateDownloadState.Failed(
              e.message ?: "Download failed. Try again or download from GitHub.",
            ),
          )
        }
      }
    }
  }

  fun cancelDownload() {
    downloadJob?.cancel()
    downloadJob = null
    _uiState.update { it.copy(downloadState = UpdateDownloadState.Idle) }
  }

  fun installDownloadedApk() {
    val state = _uiState.value.downloadState
    val filePath = when (state) {
      is UpdateDownloadState.ReadyToInstall -> state.filePath
      is UpdateDownloadState.NeedsInstallPermission -> state.filePath
      else -> return
    }
    val file = File(filePath)
    if (!GitHubUpdateClient.isValidApkFile(file)) {
      _uiState.update { it.copy(downloadState = UpdateDownloadState.Idle) }
      startDownloadAndInstall()
      return
    }
    launchInstallerOrRequestPermission(file)
  }

  /**
   * Called on Activity resume after returning from Android's "Install unknown apps" settings.
   * Automatically continues installing if the user granted install permission.
   */
  fun onHostResumed() {
    val state = _uiState.value.downloadState
    if (state is UpdateDownloadState.NeedsInstallPermission && canRequestPackageInstalls()) {
      val file = File(state.filePath)
      if (GitHubUpdateClient.isValidApkFile(file)) {
        launchInstallerOrRequestPermission(file)
      } else {
        _uiState.update { it.copy(downloadState = UpdateDownloadState.Idle) }
      }
    }
  }

  fun openUnknownSourcesSettings(): Boolean {
    val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
      data = Uri.parse("package:${appContext.packageName}")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
      appContext.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  fun openReleasePageInBrowser(url: String? = null): Boolean {
    val targetUrl = url ?: _uiState.value.availableUpdate?.releaseUrl
      ?: GitHubReleaseParser.RELEASES_PAGE_URL
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
      appContext.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  private fun canRequestPackageInstalls(): Boolean =
    appContext.packageManager.canRequestPackageInstalls()

  private fun launchInstallerOrRequestPermission(apkFile: File) {
    if (!canRequestPackageInstalls()) {
      _uiState.update {
        it.copy(
          downloadState = UpdateDownloadState.NeedsInstallPermission(
            filePath = apkFile.absolutePath,
            fileName = apkFile.name,
          ),
        )
      }
      return
    }

    _uiState.update {
      it.copy(
        downloadState = UpdateDownloadState.ReadyToInstall(
          filePath = apkFile.absolutePath,
          fileName = apkFile.name,
        ),
      )
    }

    val contentUri = FileProvider.getUriForFile(
      appContext,
      "${appContext.packageName}.fileprovider",
      apkFile,
    )
    val installIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(contentUri, APK_MIME_TYPE)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    val launched = runCatching {
      appContext.startActivity(installIntent)
      true
    }.getOrDefault(false)

    if (!launched) {
      _uiState.update {
        it.copy(
          downloadState = UpdateDownloadState.Failed(
            "Unable to open Android installer. Try opening the release on GitHub."
          ),
        )
      }
    }
  }

  private fun findDownloadedApkState(update: AppUpdateInfo): UpdateDownloadState? {
    val rawName = update.apkFileName ?: return null
    val safeName = GitHubUpdateClient.sanitizeApkFileName(rawName)
    val file = File(updatesDir, safeName)
    if (!GitHubUpdateClient.isValidApkFile(file)) return null
    val expectedSize = update.apkSizeBytes
    if (expectedSize != null && file.length() != expectedSize) return null
    return if (canRequestPackageInstalls()) {
      UpdateDownloadState.ReadyToInstall(filePath = file.absolutePath, fileName = file.name)
    } else {
      UpdateDownloadState.NeedsInstallPermission(filePath = file.absolutePath, fileName = file.name)
    }
  }

  private fun clearDownloadedApks() {
    if (!updatesDir.exists()) return
    updatesDir.listFiles()?.forEach { it.delete() }
  }

  companion object {
    const val UPDATES_CACHE_SUBDIR = "updates"
    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    private const val FOREGROUND_THROTTLE_MS = 6L * 60L * 60L * 1000L // 6 hours

    fun readInstalledVersionName(context: Context): String {
      return runCatching {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(0L),
          )
        } else {
          @Suppress("DEPRECATION")
          context.packageManager.getPackageInfo(context.packageName, 0)
        }
        packageInfo.versionName?.takeIf { it.isNotBlank() } ?: "1.0"
      }.getOrDefault("1.0")
    }
  }
}
