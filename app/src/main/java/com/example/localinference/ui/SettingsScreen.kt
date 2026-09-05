package com.example.localinference.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsState()
    var host by remember { mutableStateOf(s.settings.mqttHost) }
    var port by remember { mutableStateOf(s.settings.mqttPort.toString()) }
    var user by remember { mutableStateOf(s.settings.mqttUser) }
    var pass by remember { mutableStateOf(s.settings.mqttPass) }
    var tls by remember { mutableStateOf(s.settings.mqttTls) }
    var topic by remember { mutableStateOf(s.settings.mqttTopic) }
    var endpoint by remember { mutableStateOf(s.settings.cloudEndpoint) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("MQTT broker", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter { ch -> ch.isDigit() }.take(5) },
                label = { Text("Port") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username (optional)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = pass,
                onValueChange = { pass = it },
                label = { Text("Password (optional)") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = tls, onCheckedChange = { tls = it })
                Spacer(Modifier.width(8.dp))
                Text("Use TLS (ssl://)")
            }
            OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topic") }, modifier = Modifier.fillMaxWidth())

            Divider()
            Text("Cloud (Colab) endpoint", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = endpoint, onValueChange = { endpoint = it },
                label = { Text("Base URL (e.g. https://xxxx.ngrok-free.app)") },
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    vm.updateSettings(
                        s.settings.copy(
                            mqttHost = host.trim(),
                            mqttPort = port.toIntOrNull() ?: 1883,
                            mqttUser = user.trim(),
                            mqttPass = pass,
                            mqttTls = tls,
                            mqttTopic = topic.trim().ifBlank { "localinference/results" },
                            cloudEndpoint = endpoint.trim(),
                        )
                    )
                    onBack()
                },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Save")
            }
        }
    }
}
