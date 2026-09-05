package com.example.localinference.settings

import android.content.Context
import android.content.SharedPreferences

data class Settings(
    val mqttHost: String = "broker.hivemq.com",
    val mqttPort: Int = 1883,
    val mqttUser: String = "",
    val mqttPass: String = "",
    val mqttTls: Boolean = false,
    val mqttTopic: String = "localinference/results",
    val cloudEndpoint: String = "https://example.ngrok-free.app",
    val clientId: String = "android-${System.currentTimeMillis()}",
)

class AppSettings(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("local_inference", Context.MODE_PRIVATE)

    fun load(): Settings = Settings(
        mqttHost = prefs.getString(K_HOST, "broker.hivemq.com") ?: "broker.hivemq.com",
        mqttPort = prefs.getInt(K_PORT, 1883),
        mqttUser = prefs.getString(K_USER, "") ?: "",
        mqttPass = prefs.getString(K_PASS, "") ?: "",
        mqttTls = prefs.getBoolean(K_TLS, false),
        mqttTopic = prefs.getString(K_TOPIC, "localinference/results")
            ?: "localinference/results",
        cloudEndpoint = prefs.getString(K_ENDPOINT, "https://example.ngrok-free.app")
            ?: "https://example.ngrok-free.app",
        clientId = prefs.getString(K_CLIENT, null)
            ?: "android-${System.currentTimeMillis()}".also { prefs.edit().putString(K_CLIENT, it).apply() },
    )

    fun save(s: Settings) {
        prefs.edit()
            .putString(K_HOST, s.mqttHost)
            .putInt(K_PORT, s.mqttPort)
            .putString(K_USER, s.mqttUser)
            .putString(K_PASS, s.mqttPass)
            .putBoolean(K_TLS, s.mqttTls)
            .putString(K_TOPIC, s.mqttTopic)
            .putString(K_ENDPOINT, s.cloudEndpoint)
            .putString(K_CLIENT, s.clientId)
            .apply()
    }

    private companion object {
        const val K_HOST = "mqtt_host"
        const val K_PORT = "mqtt_port"
        const val K_USER = "mqtt_user"
        const val K_PASS = "mqtt_pass"
        const val K_TLS = "mqtt_tls"
        const val K_TOPIC = "mqtt_topic"
        const val K_ENDPOINT = "cloud_endpoint"
        const val K_CLIENT = "client_id"
    }
}
