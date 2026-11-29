package com.shankumar.swan.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shankumar.swan.data.Downloader
import com.shankumar.swan.data.FetchResult
import com.shankumar.swan.data.Instagram
import com.shankumar.swan.data.LinkParser
import com.shankumar.swan.data.MediaKind
import com.shankumar.swan.data.RecentItem
import com.shankumar.swan.data.Recents
import com.shankumar.swan.data.SwanException
import com.shankumar.swan.data.UpdateInfo
import com.shankumar.swan.data.Updater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed interface SaveState {
    data object Idle : SaveState
    data class Running(val progress: Float) : SaveState
    data object Done : SaveState
    data object Failed : SaveState
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    /** Downloaded; [needsPermission] means Android's "Install unknown apps" switch is still off. */
    data class Ready(val info: UpdateInfo, val file: File, val needsPermission: Boolean = false) : UpdateState
    data class Failed(val message: String, val info: UpdateInfo? = null) : UpdateState
}

data class UiState(
    val input: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    /** What each fetch step got back, shown under "Details" on errors. */
    val errorDetails: List<String> = emptyList(),
    val needsLogin: Boolean = false,
    val result: FetchResult? = null,
    val saves: Map<Int, SaveState> = emptyMap(),
    val user: String? = null,
    val recents: List<RecentItem> = emptyList(),
    val toast: String? = null,
    val toastId: Long = 0,
    val preview: Int? = null,
    val update: UpdateState = UpdateState.Idle,
    val updateBannerHidden: Boolean = false,
)

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(UiState(recents = Recents.load(app)))
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var fetchJob: Job? = null
    private var saveAllJob: Job? = null

    private var updateJob: Job? = null

    init {
        Instagram.init(app)
        refreshUser()
        checkForUpdates(manual = false)
    }

    fun onInput(text: String) = _state.update { it.copy(input = text) }

    fun fetch(text: String = _state.value.input) {
        val link = LinkParser.extractLink(text)
        if (link.isBlank()) return
        fetchJob?.cancel()
        saveAllJob?.cancel()
        _state.update { it.copy(input = link, loading = true, error = null, needsLogin = false, result = null, saves = emptyMap(), preview = null) }
        fetchJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { Instagram.fetch(link) }
                _state.update { it.copy(loading = false, result = result, recents = Recents.add(app, link, result)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SwanException) {
                _state.update { it.copy(loading = false, error = e.message, needsLogin = e.needsLogin, errorDetails = Instagram.lastTrail) }
            } catch (e: IOException) {
                _state.update { it.copy(loading = false, error = "Network problem. Check your connection and try again.",
                    errorDetails = Instagram.lastTrail + "${e.javaClass.simpleName}: ${e.message}") }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = "Something went wrong: ${e.message ?: e::class.simpleName}") }
            }
        }
    }

    fun save(index: Int) {
        viewModelScope.launch { saveOne(index, announce = true) }
    }

    fun saveAll() {
        val n = _state.value.result?.items?.size ?: return
        saveAllJob?.cancel()
        saveAllJob = viewModelScope.launch {
            for (i in 0 until n) saveOne(i, announce = false)
            // Count from the final state, so items that were already saving count too.
            val ok = _state.value.saves.count { it.value == SaveState.Done }
            toast(if (ok == n) "Saved all $n to your gallery" else "Saved $ok of $n")
        }
    }

    /** Returns true when the item is (now) saved. */
    private suspend fun saveOne(index: Int, announce: Boolean): Boolean {
        val result = _state.value.result ?: return false
        val item = result.items.getOrNull(index) ?: return false
        when (_state.value.saves[index]) {
            SaveState.Done -> return true
            is SaveState.Running -> return false
            else -> {}
        }
        setSave(index, SaveState.Running(0f))
        return try {
            Downloader.save(app, item) { p -> setSave(index, SaveState.Running(p)) }
            setSave(index, SaveState.Done)
            if (announce) toast(if (item.kind == MediaKind.VIDEO) "Saved to Movies/Swan" else "Saved to Pictures/Swan")
            true
        } catch (e: CancellationException) {
            setSave(index, SaveState.Idle)
            throw e
        } catch (e: Exception) {
            setSave(index, SaveState.Failed)
            if (announce) toast("Couldn't save. Tap to retry.")
            false
        }
    }

    private fun setSave(i: Int, s: SaveState) = _state.update {
        // Ignore late progress updates for a result that has since been replaced.
        if (it.result == null) it else it.copy(saves = it.saves + (i to s))
    }

    /** Reads the saved login; only right after logging in does it ask Instagram for the username, once. */
    fun refreshUser(retryAfterLogin: Boolean = false) {
        viewModelScope.launch {
            val user = withContext(Dispatchers.IO) {
                if (retryAfterLogin && Instagram.isLoggedIn) runCatching { Instagram.onLoggedIn() }.getOrNull()
                else Instagram.savedUsername
            }
            _state.update { it.copy(user = user) }
            if (retryAfterLogin && user != null) {
                toast("Logged in as @$user")
                if (_state.value.needsLogin && _state.value.input.isNotBlank()) fetch()
            }
        }
    }

    fun logout() {
        Instagram.logout()
        _state.update { it.copy(user = null) }
        toast("Logged out")
    }

    /** Back to the start screen. */
    fun clearResult() {
        fetchJob?.cancel()
        saveAllJob?.cancel()
        _state.update { it.copy(input = "", result = null, error = null, needsLogin = false, loading = false, saves = emptyMap(), preview = null) }
    }

    fun clearRecents() {
        Recents.clear(app)
        _state.update { it.copy(recents = emptyList()) }
    }

    /* ------------------------------------------------------------ updates */

    fun checkForUpdates(manual: Boolean) {
        val current = _state.value.update
        if (current is UpdateState.Checking || current is UpdateState.Downloading || current is UpdateState.Ready) return
        updateJob = viewModelScope.launch {
            if (manual) _state.update { it.copy(update = UpdateState.Checking) }
            val next = try {
                Updater.check()?.let { UpdateState.Available(it) } ?: UpdateState.UpToDate
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A failed background check stays silent; only a manual check reports it.
                if (manual) UpdateState.Failed(e.message ?: "Couldn't check for updates") else UpdateState.Idle
            }
            _state.update { it.copy(update = next, updateBannerHidden = it.updateBannerHidden && next !is UpdateState.Available) }
        }
    }

    fun downloadUpdate() {
        val info = when (val u = _state.value.update) {
            is UpdateState.Available -> u.info
            is UpdateState.Failed -> u.info ?: return
            else -> return
        }
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            _state.update { it.copy(update = UpdateState.Downloading(info, 0f), updateBannerHidden = false) }
            try {
                val file = Updater.download(app, info) { p ->
                    _state.update { s -> if (s.update is UpdateState.Downloading) s.copy(update = UpdateState.Downloading(info, p)) else s }
                }
                _state.update { it.copy(update = UpdateState.Ready(info, file)) }
                installUpdate()
            } catch (e: CancellationException) {
                _state.update { it.copy(update = UpdateState.Available(info)) }
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(update = UpdateState.Failed(e.message ?: "Download failed", info)) }
            }
        }
    }

    fun cancelUpdateDownload() { updateJob?.cancel() }

    fun installUpdate() {
        val ready = _state.value.update as? UpdateState.Ready ?: return
        if (!Updater.canInstall(app)) {
            _state.update { it.copy(update = ready.copy(needsPermission = true)) }
            Updater.openInstallPermissionSettings(app)
            return
        }
        try {
            Updater.install(app, ready.file)
            _state.update { it.copy(update = ready.copy(needsPermission = false)) }
        } catch (e: Exception) {
            _state.update { it.copy(update = UpdateState.Failed(e.message ?: "Couldn't start the installer", ready.info)) }
        }
    }

    /** Back from Android's "Install unknown apps" screen: carry on if the switch is now on. */
    fun onResume() {
        val u = _state.value.update
        if (u is UpdateState.Ready && u.needsPermission && Updater.canInstall(app)) installUpdate()
    }

    fun hideUpdateBanner() = _state.update { it.copy(updateBannerHidden = true) }

    fun openPreview(i: Int?) = _state.update { it.copy(preview = i) }

    fun toast(msg: String) = _state.update { it.copy(toast = msg, toastId = it.toastId + 1) }
    fun hideToast(id: Long) = _state.update { if (it.toastId == id) it.copy(toast = null) else it }
}
