package com.example.localinference.mqtt

import android.util.Log
import com.example.localinference.settings.Settings
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import org.json.JSONObject

class MqttPublisher(@Volatile private var settings: Settings) {

    @Volatile private var client: MqttClient? = null

    fun updateSettings(new: Settings) {
        if (new.mqttHost != settings.mqttHost ||
            new.mqttPort != settings.mqttPort ||
            new.mqttTls != settings.mqttTls ||
            new.clientId != settings.clientId) {
            disconnect()
        }
        settings = new
    }

    @Synchronized
    private fun ensureConnected(): MqttClient {
        client?.takeIf { it.isConnected }?.let { return it }
        val scheme = if (settings.mqttTls) "ssl" else "tcp"
        val uri = "$scheme://${settings.mqttHost}:${settings.mqttPort}"
        val c = MqttClient(uri, settings.clientId, MemoryPersistence())
        val opts = MqttConnectOptions().apply {
            isAutomaticReconnect = true
            isCleanSession = true
            connectionTimeout = 10
            keepAliveInterval = 30
            if (settings.mqttUser.isNotBlank()) {
                userName = settings.mqttUser
                if (settings.mqttPass.isNotBlank()) password = settings.mqttPass.toCharArray()
            }
        }
        c.connect(opts)
        client = c
        return c
    }

    fun publish(payload: JSONObject): Result<Unit> = runCatching {
        val c = ensureConnected()
        val msg = MqttMessage(payload.toString().toByteArray(Charsets.UTF_8)).apply {
            qos = 0
            isRetained = false
        }
        c.publish(settings.mqttTopic, msg)
    }.onFailure { Log.w("MqttPublisher", "publish failed: ${it.message}") }

    @Synchronized
    fun disconnect() {
        client?.let { c ->
            runCatching { if (c.isConnected) c.disconnect() }
            runCatching { c.close() }
        }
        client = null
    }
}
