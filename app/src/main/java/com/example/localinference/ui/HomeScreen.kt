package com.example.localinference.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.localinference.infer.Runtime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: MainViewModel, onSettings: () -> Unit) {
    val state by vm.state.collectAsState()
    val ctx = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Inference Test") },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                },
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = 12.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
        ) {
            item { Text("Pick an image", style = MaterialTheme.typography.titleSmall) }
            if (state.images.isEmpty()) {
                item {
                    Text(
                        "No images bundled. Drop JPEGs named people_01.jpg … people_10.jpg into app/src/main/assets/images/ and rebuild.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.images) { name ->
                        val selected = state.selectedImage == name
                        val bmp = remember(name) {
                            runCatching {
                                ctx.assets.open("images/$name").use {
                                    BitmapFactory.decodeStream(it)
                                }
                            }.getOrNull()
                        }
                        Box(
                            Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.LightGray,
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .background(Color(0xFFEEEEEE))
                                .clickable { vm.selectImage(name) },
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                    }
                }
            }

            state.selectedImage?.let { name ->
                item {
                    val preview = remember(name) {
                        runCatching {
                            ctx.assets.open("images/$name").use { BitmapFactory.decodeStream(it) }
                        }.getOrNull()
                    }
                    if (preview != null) {
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 240.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
                item { Text(name, style = MaterialTheme.typography.bodySmall) }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Runtime:", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = state.runtime == Runtime.TFLITE,
                        onClick = { vm.setRuntime(Runtime.TFLITE) },
                        label = { Text("TFLite") },
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = state.runtime == Runtime.PYTORCH,
                        onClick = { vm.setRuntime(Runtime.PYTORCH) },
                        label = { Text("PyTorch") },
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.runLocal() }, enabled = !state.running, modifier = Modifier.weight(1f)) {
                        Text("Run local")
                    }
                    Button(onClick = { vm.runCloud() }, enabled = !state.running, modifier = Modifier.weight(1f)) {
                        Text("Run cloud")
                    }
                    Button(onClick = { vm.runBoth() }, enabled = !state.running, modifier = Modifier.weight(1f)) {
                        Text("Run both")
                    }
                }
            }

            if (state.running) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }
            if (state.status.isNotBlank()) {
                item { Text(state.status, style = MaterialTheme.typography.bodySmall) }
            }

            item { Divider() }
            item { Text("Results (sorted by latency)", style = MaterialTheme.typography.titleSmall) }
            val sorted = state.results.sortedBy { it.processTimeMs }
            items(sorted) { row -> ResultCard(row) }
        }
    }
}

@Composable
private fun ResultCard(row: ResultRow) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${row.model}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                val tag = "${row.source}/${row.runtime}" + (row.accelerator?.let { "/$it" } ?: "")
                AssistChip(onClick = {}, label = { Text(tag) })
            }
            val countText = if (row.count < 0) "—" else row.count.toString()
            Text(
                "count: $countText  •  process: ${row.processTimeMs} ms" +
                    (row.uploadTimeMs?.let { "  •  upload: $it ms" } ?: "") +
                    (row.roundtripMs?.let { "  •  rtt: $it ms" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            row.error?.let {
                Text("error: $it", color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
