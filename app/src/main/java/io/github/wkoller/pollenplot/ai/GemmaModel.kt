package io.github.wkoller.pollenplot.ai

import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CancellationException
import androidx.core.content.edit
import android.util.Log
import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import io.github.wkoller.pollenplot.BuildConfig
import io.github.wkoller.pollenplot.R
import io.github.wkoller.pollenplot.download.DownloadSpec
import io.github.wkoller.pollenplot.download.DownloadState
import io.github.wkoller.pollenplot.download.VerifiedDownload
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Gemma 4 E2B on the phone, for the garden assistant. It is downloaded when the user asks (on Wi-Fi unless they agree
 * to mobile data, resumable, and checked against its pinned SHA-256), loaded into LiteRT-LM only while it is in use,
 * and released after two idle minutes. It reads photos as well as text, so it can look at a plant's cut-out.
 */
class GemmaModel(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    private var engine: Engine? = null
    private var idleJob: Job? = null

    val download = VerifiedDownload(
        context,
        DownloadSpec(
            key = "gemma-4-e2b",
            url = BuildConfig.GEMMA_URL,
            directory = "models",
            fileName = FILE,
            bytes = BuildConfig.GEMMA_BYTES,
            sha256 = BuildConfig.GEMMA_SHA256,
            title = context.getString(R.string.models_gemma),
            description = context.getString(R.string.models_gemma_notification),
            spaceMargin = SPACE_MARGIN,
        ),
    )

    val state: StateFlow<DownloadState> get() = download.state

    val ready: Boolean get() = download.state.value == DownloadState.Complete

    val isLoaded: Boolean get() = engine != null

    init {
        scope.launch {
            download.refresh()
            if (download.state.value is DownloadState.Downloading || download.state.value is DownloadState.WaitingForWifi) download.watch()
        }
    }

    /** Whether the model in memory runs on the GPU. */
    private var onGpu = false

    /** What this phone's GPU did with this very model file: a phone where only the CPU could answer keeps to the CPU. */
    private val prefs = context.getSharedPreferences("gemma", Context.MODE_PRIVATE)
    private var cpuOnly: Boolean
        get() = prefs.getString(KEY_CPU_ONLY, null) == BuildConfig.GEMMA_SHA256
        set(value) = prefs.edit { if (value) putString(KEY_CPU_ONLY, BuildConfig.GEMMA_SHA256) else remove(KEY_CPU_ONLY) }

    /**
     * Runs [block] with the model loaded, loading it first if it is not. Some phones load the model on the GPU and then
     * fail to answer with it, so a [block] that fails there is run once more, from its start, on the CPU. When that
     * works, the phone keeps to the CPU for this model.
     */
    suspend fun <T> withEngine(block: suspend (Engine) -> T): T = lock.withLock {
        idleJob?.cancel()
        try {
            val loaded = engine ?: load(gpu = !cpuOnly)
            // Loading cannot be interrupted, so someone who stopped waiting is noticed here.
            currentCoroutineContext().ensureActive()
            try {
                block(loaded)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                if (!onGpu) throw error
                Log.w(TAG, "Gemma 4 failed on the GPU, so it is tried on the CPU", error)
                engine = null
                runCatching { loaded.close() }
                block(load(gpu = false)).also { cpuOnly = true }
            }
        } finally {
            idleJob = scope.launch {
                delay(IDLE_UNLOAD_MS)
                unload()
            }
        }
    }

    /** Removes the model from the phone. */
    suspend fun delete() {
        unload()
        download.cancel()
    }

    fun unload() {
        scope.launch {
            lock.withLock {
                engine?.close()
                engine = null
            }
        }
    }

    /**
     * Loads the model and keeps it in [engine]. It runs to its end even when nobody waits for it any more, so a model
     * that has just taken gigabytes of memory is never lost track of; the idle unload then lets go of it.
     */
    private suspend fun load(gpu: Boolean): Engine = withContext(NonCancellable + Dispatchers.Default) {
        check(ready) { "Gemma 4 is not on the phone" }
        // The GPU is faster and uses less memory; not every phone supports it, so the CPU is the fallback, for the
        // text and the image encoder alike.
        var lastError: Throwable? = null
        for (backend in listOfNotNull<() -> Backend>({ Backend.GPU() }.takeIf { gpu }, { Backend.CPU() })) {
            var candidate: Engine? = null
            try {
                candidate = Engine(EngineConfig(download.file.path, backend(), backend(), null, MAX_TOKENS, MAX_IMAGES, context.cacheDir.path))
                candidate.initialize()
                engine = candidate
                onGpu = backend() is Backend.GPU
                return@withContext candidate
            } catch (error: Throwable) {
                // What a failed load had already taken is given back before the next try.
                runCatching { candidate?.close() }
                lastError = error
            }
        }
        throw IllegalStateException("Gemma 4 could not be loaded", lastError)
    }

    private companion object {
        const val TAG = "GemmaModel"
        const val KEY_CPU_ONLY = "cpu_only"
        const val FILE = "gemma-4-E2B-it.litertlm"
        const val SPACE_MARGIN = 400L * 1024 * 1024
        const val MAX_TOKENS = 4096
        const val MAX_IMAGES = 1
        const val IDLE_UNLOAD_MS = 2 * 60 * 1000L
    }
}
