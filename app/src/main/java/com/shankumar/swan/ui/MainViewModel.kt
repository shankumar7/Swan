package com.shankumar.swan.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shankumar.swan.data.Downloader
import com.shankumar.swan.data.FetchResult
import com.shankumar.swan.data.Instagram
import com.shankumar.swan.data.LinkParser
import com.shankumar.swan.data.MediaKind
import com.shankumar.swan.data.Recents
import com.shankumar.swan.data.SwanException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

sealed interface SaveState {
    data object Idle : SaveState
    data class Running(val progress: Float) : SaveState
    data object Done : SaveState
    data object Failed : SaveState
}

data class UiState(
    val input: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val needsLogin: Boolean = false,
    val result: FetchResult? = null,
    val saves: Map<Int, SaveState> = emptyMap(),
    val user: String? = null,
    val recents: List<String> = emptyList(),
    val toast: String? = null,
    val toastId: Long = 0,
    val preview: Int? = null,
)

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(UiState(recents = Recents.load(app)))
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var fetchJob: Job? = null
    private var saveAllJob: Job? = null

    init { refreshUser() }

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
                _state.update { it.copy(loading = false, result = result, recents = Recents.add(app, link)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SwanException) {
                _state.update { it.copy(loading = false, error = e.message, needsLogin = e.needsLogin) }
            } catch (e: IOException) {
                _state.update { it.copy(loading = false, error = "Network problem. Check your connection and try again.") }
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
            var ok = 0
            for (i in 0 until n) if (saveOne(i, announce = false)) ok++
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

    fun refreshUser(retryAfterLogin: Boolean = false) {
        viewModelScope.launch {
            val user = withContext(Dispatchers.IO) { runCatching { Instagram.currentUsername() }.getOrNull() }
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

    fun clearRecents() {
        Recents.clear(app)
        _state.update { it.copy(recents = emptyList()) }
    }

    fun openPreview(i: Int?) = _state.update { it.copy(preview = i) }

    fun toast(msg: String) = _state.update { it.copy(toast = msg, toastId = it.toastId + 1) }
    fun hideToast(id: Long) = _state.update { if (it.toastId == id) it.copy(toast = null) else it }
}
