package com.example.localinference.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.localinference.cloud.CloudClient
import com.example.localinference.infer.InferenceResult
import com.example.localinference.infer.ModelRegistry
import com.example.localinference.infer.PytorchRunner
import com.example.localinference.infer.Runtime
import com.example.localinference.infer.TfliteRunner
import com.example.localinference.mqtt.MqttPublisher
import com.example.localinference.settings.AppSettings
import com.example.localinference.settings.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream

data class ResultRow(
    val source: String,    // "android" | "colab"
    val runtime: String,   // "tflite" | "pytorch" | "colab-python"
    val model: String,
    val count: Int,
    val countMethod: String,
    val processTimeMs: Long,
    val uploadTimeMs: Long? = null,
    val roundtripMs: Long? = null,
    val accelerator: String? = null,
    val error: String? = null,
)

data class UiState(
    val images: List<String> = emptyList(),
    val selectedImage: String? = null,
    val runtime: Runtime = Runtime.TFLITE,
    val running: Boolean = false,
    val results: List<ResultRow> = emptyList(),
    val status: String = "",
    val settings: Settings = Settings(),
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val settingsStore = AppSettings(app)
    private val tflite = TfliteRunner(app)
    private val pytorch = PytorchRunner(app)
    private val mqtt: MqttPublisher

    private val _state = MutableStateFlow(UiState(settings = settingsStore.load()))
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        mqtt = MqttPublisher(_state.value.settings)
        loadImages()
    }

    private fun loadImages() {
        val files = (getApplication<Application>().assets.list("images") ?: emptyArray())
            .filter { it.startsWith("people_") && (it.endsWith(".jpg") || it.endsWith(".jpeg")) }
            .sorted()
        _state.update { it.copy(images = files, selectedImage = files.firstOrNull()) }
    }

    fun selectImage(name: String) = _state.update { it.copy(selectedImage = name) }

    fun setRuntime(r: Runtime) = _state.update { it.copy(runtime = r) }

    fun updateSettings(s: Settings) {
        settingsStore.save(s)
        mqtt.updateSettings(s)
        _state.update { it.copy(settings = s) }
    }

    fun runLocal() = runRequested(local = true, cloud = false)
    fun runCloud() = runRequested(local = false, cloud = true)
    fun runBoth() = runRequested(local = true, cloud = true)

    private fun runRequested(local: Boolean, cloud: Boolean) {
        val image = _state.value.selectedImage ?: return
        if (_state.value.running) return
        _state.update { it.copy(running = true, status = "running…", results = emptyList()) }
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = getApplication<Application>().assets.open("images/$image").use { it.readBytes() }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: run {
                    _state.update { it.copy(running = false, status = "failed to decode $image") }
                    return@launch
                }
            if (local) runLocalAll(image, bitmap)
            if (cloud) runCloudAll(image, jpegBytes(bitmap, bytes))
            _state.update { it.copy(running = false, status = "done") }
        }
    }

    private fun jpegBytes(bitmap: Bitmap, original: ByteArray): ByteArray {
        // Prefer original asset bytes (already JPEG) for cleaner upload timing.
        if (original.isNotEmpty()) return original
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        return out.toByteArray()
    }

    private suspend fun runLocalAll(imageId: String, bitmap: Bitmap) = withContext(Dispatchers.Default) {
        val runtime = _state.value.runtime
        ModelRegistry.ALL.forEach { spec ->
            val r: InferenceResult = when (runtime) {
                Runtime.TFLITE -> tflite.run(spec, bitmap)
                Runtime.PYTORCH -> pytorch.run(spec, bitmap)
            }
            val row = ResultRow(
                source = "android",
                runtime = if (runtime == Runtime.TFLITE) "tflite" else "pytorch",
                model = r.model,
                count = r.count,
                countMethod = if (r.countMethod.name == "DETECTION") "detection" else "classification-topk",
                processTimeMs = r.processTimeMs,
                error = r.error,
            )
            appendResult(row)
            publish(row, imageId)
        }
    }

    private suspend fun runCloudAll(imageId: String, jpeg: ByteArray) = withContext(Dispatchers.IO) {
        val endpoint = _state.value.settings.cloudEndpoint
        val client = CloudClient(endpoint)
        ModelRegistry.ALL.forEach { spec ->
            val call = client.infer(imageId, jpeg, spec.key)
            if (call.error != null) {
                val row = ResultRow(
                    source = "colab", runtime = "colab-python", model = spec.key,
                    count = -1, countMethod = "n/a", processTimeMs = 0,
                    roundtripMs = call.roundtripMs, error = call.error,
                )
                appendResult(row)
                publish(row, imageId)
                return@forEach
            }
            val obj = if (call.results.length() > 0) call.results.getJSONObject(0) else JSONObject()
            val row = ResultRow(
                source = "colab",
                runtime = obj.optString("runtime", "colab-python"),
                model = obj.optString("model", spec.key),
                count = obj.optInt("count", -1),
                countMethod = obj.optString("count_method", "detection"),
                processTimeMs = obj.optLong("process_time_ms", 0),
                uploadTimeMs = if (obj.has("upload_time_ms")) obj.optLong("upload_time_ms") else null,
                roundtripMs = call.roundtripMs,
                accelerator = obj.optString("accelerator").takeIf { it.isNotEmpty() },
            )
            appendResult(row)
            publish(row, imageId)
        }
    }

    private fun appendResult(row: ResultRow) {
        _state.update { it.copy(results = it.results + row) }
    }

    private fun publish(row: ResultRow, imageId: String) {
        val payload = JSONObject().apply {
            put("image_id", imageId)
            put("source", row.source)
            put("runtime", row.runtime)
            put("model", row.model)
            put("count", row.count)
            put("count_method", row.countMethod)
            put("process_time_ms", row.processTimeMs)
            row.uploadTimeMs?.let { put("upload_time_ms", it) }
            row.roundtripMs?.let { put("roundtrip_time_ms", it) }
            row.accelerator?.let { put("accelerator", it) }
            row.error?.let { put("error", it) }
            put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("ts", System.currentTimeMillis())
        }
        mqtt.publish(payload)
    }

    override fun onCleared() {
        tflite.close()
        pytorch.close()
        mqtt.disconnect()
        super.onCleared()
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(app) as T
    }
}
