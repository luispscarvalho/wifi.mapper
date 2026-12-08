package br.com.wifimapper

import java.time.LocalDateTime

data class Wifi(
    val ssid: String,
    val bssid: String,
    val frequencia: Int,
    val intensidadeSinal: Int,
    val capacidades: String,
    val latitude: Double?,
    val longitude: Double?,
    val dataHora: LocalDateTime
)
