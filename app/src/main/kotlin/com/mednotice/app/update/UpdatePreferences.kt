package com.mednotice.app.update

import android.content.Context
import android.content.SharedPreferences

class UpdatePreferences(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  var autoCheckEnabled: Boolean
    get() = prefs.getBoolean(KEY_AUTO_CHECK_ENABLED, true)
    set(value) {
      prefs.edit().putBoolean(KEY_AUTO_CHECK_ENABLED, value).apply()
    }

  var lastCheckedAtMillis: Long?
    get() = prefs.getLong(KEY_LAST_CHECKED_AT, -1L).takeIf { it > 0L }
    set(value) {
      if (value == null) {
        prefs.edit().remove(KEY_LAST_CHECKED_AT).apply()
      } else {
        prefs.edit().putLong(KEY_LAST_CHECKED_AT, value).apply()
      }
    }

  var lastNotifiedTag: String?
    get() = prefs.getString(KEY_LAST_NOTIFIED_TAG, null)
    set(value) {
      prefs.edit().putString(KEY_LAST_NOTIFIED_TAG, value).apply()
    }

  var dismissedBannerTag: String?
    get() = prefs.getString(KEY_DISMISSED_BANNER_TAG, null)
    set(value) {
      prefs.edit().putString(KEY_DISMISSED_BANNER_TAG, value).apply()
    }

  fun readCachedUpdate(): AppUpdateInfo? {
    val tag = prefs.getString(KEY_CACHED_TAG, null)?.takeIf { it.isNotBlank() } ?: return null
    val releaseUrl = prefs.getString(KEY_CACHED_RELEASE_URL, null)?.takeIf { it.isNotBlank() }
      ?: return null
    return AppUpdateInfo(
      tagName = tag,
      versionDisplay = prefs.getString(KEY_CACHED_VERSION, null)
        ?: tag.removePrefix("v").removePrefix("V"),
      releaseTitle = prefs.getString(KEY_CACHED_TITLE, null) ?: "Med Notice $tag",
      releaseNotes = prefs.getString(KEY_CACHED_NOTES, null).orEmpty(),
      releaseUrl = releaseUrl,
      apkDownloadUrl = prefs.getString(KEY_CACHED_APK_URL, null)?.ifBlank { null },
      apkFileName = prefs.getString(KEY_CACHED_APK_NAME, null)?.ifBlank { null },
      apkSizeBytes = prefs.getLong(KEY_CACHED_APK_SIZE, -1L).takeIf { it > 0L },
      publishedAtIso = prefs.getString(KEY_CACHED_PUBLISHED_AT, null)?.ifBlank { null },
    )
  }

  fun saveCachedUpdate(update: AppUpdateInfo?) {
    val editor = prefs.edit()
    if (update == null) {
      editor
        .remove(KEY_CACHED_TAG)
        .remove(KEY_CACHED_VERSION)
        .remove(KEY_CACHED_TITLE)
        .remove(KEY_CACHED_NOTES)
        .remove(KEY_CACHED_RELEASE_URL)
        .remove(KEY_CACHED_APK_URL)
        .remove(KEY_CACHED_APK_NAME)
        .remove(KEY_CACHED_APK_SIZE)
        .remove(KEY_CACHED_PUBLISHED_AT)
    } else {
      editor
        .putString(KEY_CACHED_TAG, update.tagName)
        .putString(KEY_CACHED_VERSION, update.versionDisplay)
        .putString(KEY_CACHED_TITLE, update.releaseTitle)
        .putString(KEY_CACHED_NOTES, update.releaseNotes)
        .putString(KEY_CACHED_RELEASE_URL, update.releaseUrl)
        .putString(KEY_CACHED_APK_URL, update.apkDownloadUrl)
        .putString(KEY_CACHED_APK_NAME, update.apkFileName)
        .putLong(KEY_CACHED_APK_SIZE, update.apkSizeBytes ?: -1L)
        .putString(KEY_CACHED_PUBLISHED_AT, update.publishedAtIso)
    }
    editor.apply()
  }

  companion object {
    private const val PREFS_NAME = "med_notice_updates"
    private const val KEY_AUTO_CHECK_ENABLED = "auto_check_enabled"
    private const val KEY_LAST_CHECKED_AT = "last_checked_at"
    private const val KEY_LAST_NOTIFIED_TAG = "last_notified_tag"
    private const val KEY_DISMISSED_BANNER_TAG = "dismissed_banner_tag"
    private const val KEY_CACHED_TAG = "cached_tag"
    private const val KEY_CACHED_VERSION = "cached_version"
    private const val KEY_CACHED_TITLE = "cached_title"
    private const val KEY_CACHED_NOTES = "cached_notes"
    private const val KEY_CACHED_RELEASE_URL = "cached_release_url"
    private const val KEY_CACHED_APK_URL = "cached_apk_url"
    private const val KEY_CACHED_APK_NAME = "cached_apk_name"
    private const val KEY_CACHED_APK_SIZE = "cached_apk_size"
    private const val KEY_CACHED_PUBLISHED_AT = "cached_published_at"
  }
}
