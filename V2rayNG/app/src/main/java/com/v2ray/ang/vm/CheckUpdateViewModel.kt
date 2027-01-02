package com.v2ray.ang.vm

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.core.CoreNativeManager
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.UpdateCheckerManager
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CheckUpdateViewModel(application: Application) : BaseViewModel(application) {

    // This fork ships every new build as a pre-release, so pre-releases must be checked by default;
    // otherwise /releases/latest keeps pointing at the old stable build and no update is found.
    private val _checkPreRelease = MutableStateFlow(
        MmkvManager.decodeSettingsBool(AppConfig.PREF_CHECK_UPDATE_PRE_RELEASE, true)
    )
    val checkPreRelease: StateFlow<Boolean> = _checkPreRelease.asStateFlow()

    private val _updateResult = MutableStateFlow<CheckUpdateResult?>(null)
    val updateResult: StateFlow<CheckUpdateResult?> = _updateResult.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    /**
     * Download progress in percent, or -1 when the total size is unknown. Null means idle.
     */
    private val _downloadProgress = MutableStateFlow<Int?>(null)
    val downloadProgress: StateFlow<Int?> = _downloadProgress.asStateFlow()

    private var downloadJob: Job? = null

    val versionText: String by lazy {
        val libVersion = CoreNativeManager.getLibVersion()
        "v${BuildConfig.VERSION_NAME} ($libVersion)"
    }

    fun toggleCheckPreRelease(enabled: Boolean) {
        _checkPreRelease.value = enabled
        MmkvManager.encodeSettings(AppConfig.PREF_CHECK_UPDATE_PRE_RELEASE, enabled)
    }

    fun checkForUpdates() {
        launchLoading {
            try {
                val result = UpdateCheckerManager.checkForUpdate(_checkPreRelease.value)
                if (result.hasUpdate) {
                    _updateResult.value = result
                    _showUpdateDialog.value = true
                } else {
                    toastSuccess(R.string.update_already_latest_version)
                }
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to check for updates", e)
                toastError(R.string.toast_failure)
            }
        }
    }

    /**
     * Silent check when the app is opened: an available build opens the update dialog, while a
     * current install stays quiet. Runs at most once per [LAUNCH_CHECK_INTERVAL_MS].
     */
    fun checkForUpdatesOnLaunch() {
        val now = System.currentTimeMillis()
        val lastCheckedAt = MmkvManager.decodeSettingsLong(AppConfig.PREF_UPDATE_CHECKED_AT, 0L)
        if (now - lastCheckedAt < LAUNCH_CHECK_INTERVAL_MS) return
        MmkvManager.encodeSettings(AppConfig.PREF_UPDATE_CHECKED_AT, now)

        viewModelScope.launch {
            try {
                val result = UpdateCheckerManager.checkForUpdate(_checkPreRelease.value)
                if (result.hasUpdate) {
                    _updateResult.value = result
                    _showUpdateDialog.value = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Launch update check failed", e)
            }
        }
    }

    fun downloadAndInstall() {
        val result = _updateResult.value ?: return
        val downloadUrl = result.downloadUrl ?: run {
            toastError(R.string.toast_failure)
            return
        }
        if (downloadJob?.isActive == true) return

        downloadJob = viewModelScope.launch {
            val app = getApplication<Application>()
            _downloadProgress.value = -1
            try {
                val apkFile = UpdateCheckerManager.downloadApk(
                    context = app,
                    downloadUrl = downloadUrl,
                    version = result.latestVersion.orEmpty()
                ) { bytesRead, totalBytes ->
                    val percent = if (totalBytes > 0L) {
                        (bytesRead * 100L / totalBytes).toInt().coerceIn(0, 100)
                    } else {
                        -1
                    }
                    if (percent != _downloadProgress.value) {
                        _downloadProgress.value = percent
                    }
                }
                if (apkFile == null ||
                    !UpdateCheckerManager.isDownloadedApkValid(app, apkFile, result.latestVersion)
                ) {
                    apkFile?.delete()
                    toastError(R.string.update_download_failed)
                    return@launch
                }
                if (!UpdateCheckerManager.canInstallPackages(app)) {
                    UpdateCheckerManager.openInstallPermissionSettings(app)
                    toast(R.string.update_install_permission_required)
                    return@launch
                }
                UpdateCheckerManager.installApk(app, apkFile)
                _showUpdateDialog.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to download update", e)
                toastError(R.string.update_download_failed)
            } finally {
                _downloadProgress.value = null
            }
        }
    }

    fun dismissUpdateDialog() {
        downloadJob?.cancel()
        downloadJob = null
        _downloadProgress.value = null
        _showUpdateDialog.value = false
    }

    private companion object {
        /** Opening the app repeatedly must not hit the release API on every resume. */
        const val LAUNCH_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
    }
}
