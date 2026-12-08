package br.com.wifimapper

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class ServicoMapeamento() : Service() {

    companion object {
        const val INTERVALO : Long          = 10_000
        const val DURACAO_SCAN_WIFIS : Long = INTERVALO

        const val ID_CANAL                  = "canal_mapeamento_wifi"
        const val ARQUIVO_MAPEAMENTO        = "mapeamento_wifi.csv"

        lateinit var observador: ObservadorMapeamento
    }

    @Suppress("DEPRECATION")
    private inner class Executor(looper: Looper) : Handler(looper), LocationListener {
        private var executando = false

        private val localizador = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        private val escaneador  = getSystemService(Context.WIFI_SERVICE) as WifiManager

        private var latitude : Double?  = null
        private var longitude : Double? = null

        private val tarefa = object : Runnable {

            override fun run() {
                if (!executando) return

                escanearWifis()

                postDelayed(this, INTERVALO)
            }
        }

        override fun onLocationChanged(location: Location) {
            latitude = location.latitude
            longitude = location.longitude

            Log.d("wifimapper", "nova localização (latitude/longitude): ${latitude}/${longitude}")
            observador.atualizarGeolocalizacao(latitude!!, longitude!!)
        }

        @SuppressLint("MissingPermission")
        fun iniciar() {
            if (executando) return

            localizador.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, this)

            executando = true
            post(tarefa)
        }

        fun interromper() {
            executando = false

            localizador.removeUpdates(this)
            removeCallbacks(tarefa)

            observador.atualizarGeolocalizacao(0.0, 0.0)
            observador.atulizarEscaneamentoWifis(ArrayList<Wifi>())
        }

//        private var escaneamentoEmAndamento = false
//        private fun escanearWifis() {
//            if (escaneamentoEmAndamento) return
//
//            val latitudeCapturada = latitude ?: return
//            val longitudeCapturada = longitude ?: return
//
//            escaneamentoEmAndamento = true
//
//            var finalizado = false
//            val manipulador = Handler(Looper.getMainLooper())
//            lateinit var receptorWifi: BroadcastReceiver
//
//            val limiteTempo = Runnable {
//                if (!finalizado) {
//                    finalizado = true
//                    unregisterReceiver(receptorWifi)
//                    escaneamentoEmAndamento = false
//
//                    Log.d("wifimapper", "Tempo limite da varredura atingido!")
//                }
//            }
//
//            receptorWifi = object : BroadcastReceiver() {
//                @SuppressLint("MissingPermission")
//                override fun onReceive(contexto: Context?, intent: Intent?) {
//                    if (!finalizado) return
//
//                    val sucesso = intent?.getBooleanExtra(
//                        WifiManager.EXTRA_RESULTS_UPDATED,
//                        false
//                    ) ?: false
//
//                    finalizado = true
//
//                    manipulador.removeCallbacks(limiteTempo)
//                    unregisterReceiver(this)
//                    escaneamentoEmAndamento = false
//
//                    if (!sucesso) {
//                        Log.d(
//                            "wifimapper",
//                            "Varredura não atualizada pelo Android!"
//                        )
//                        return
//                    }
//
//                    val agoraMicros = SystemClock.elapsedRealtimeNanos() / 1000L
//                    val wifis = ArrayList<Wifi>()
//
//                    escaneador.scanResults.forEach { escaneado ->
//                        val idade = agoraMicros - escaneado.timestamp
//
//                        if (idade < 0 || idade > DURACAO_SCAN_WIFIS) {
//                            return@forEach
//                        }
//
//                        val dataHora = LocalDateTime.now().minusNanos(idade * 1000L)
//                        wifis.add(
//                            Wifi(
//                                escaneado.wifiSsid.toString(),
//                                escaneado.BSSID ?: "",
//                                escaneado.frequency,
//                                escaneado.level,
//                                escaneado.capabilities,
//                                latitudeCapturada,
//                                longitudeCapturada,
//                                dataHora
//                            )
//                        )
//                    }
//
//                    observador.atulizarEscaneamentoWifis(wifis)
//                    if (wifis.isNotEmpty()) {
//                        gravarWifis(wifis)
//
//                        Log.d(
//                            "wifimapper",
//                            "${wifis.size} observações Wi-Fi registradas."
//                        )
//                    } else {
//                        Log.d(
//                            "wifimapper",
//                            "Nenhum resultado recente encontrado."
//                        )
//                    }
//                }
//            }
//
//            ContextCompat.registerReceiver(
//                baseContext,
//                receptorWifi,
//                IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
//                ContextCompat.RECEIVER_EXPORTED
//            )
//
//            Log.d("wifimapper", "Solicitando varredura em $latitudeCapturada/$longitudeCapturada")
//
//            val solicitacaoAceita = escaneador.startScan()
//            if (!solicitacaoAceita) {
//                unregisterReceiver(receptorWifi)
//                escaneamentoEmAndamento = false
//
//                Log.d("wifimapper", "Android não aceitou a solicitação de varredura!")
//
//                return
//            }
//
//            // Tempo máximo de espera pelo resultado
//            manipulador.postDelayed(limiteTempo, DURACAO_SCAN_WIFIS
//            )
//        }

        @SuppressLint("MissingPermission")
        private fun escanearWifis() {
            if (latitude == null || longitude == null) return

            var escaneados = ArrayList<ScanResult>()
            var sucesso = false

            val receptorWifi = object : BroadcastReceiver() {
                override fun onReceive(contxt: Context?, intent: Intent?) {
                    sucesso = intent!!.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)
                    escaneados = escaneador.scanResults as ArrayList<ScanResult>
                }
            }
            registerReceiver(receptorWifi, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION))

            Log.d("wifimapper", "detectando conexoes wifi na latitude/longitude: $latitude/$longitude")
            escaneador.startScan()

            Handler().postDelayed({
                unregisterReceiver(receptorWifi)

                if (!sucesso) {
                    Log.d("wifimapper", "detecção de conexoes wifi não realizada!")

                    return@postDelayed
                }
                Log.d("wifimapper", "sucesso detectando conexoes wifi!")

                val agora = LocalDateTime.now()
                val wifis = ArrayList<Wifi>()
                escaneados.forEach { escaneado ->
                    wifis.add(
                        Wifi(
                            escaneado.wifiSsid.toString(), escaneado.BSSID.toString(),
                            escaneado.frequency, 0,
                            escaneado.capabilities, latitude, longitude, agora
                        )
                    )
                }

                observador.atulizarEscaneamentoWifis(wifis)

                if (wifis.isNotEmpty()) {
                    gravarWifis(wifis)
                } else {
                    Log.d(
                        "wifimapper",
                        "nenhum wifi encontrado na latitude/longitude: $latitude/$longitude"
                    )
                }
            }, DURACAO_SCAN_WIFIS)
        }

        private fun gravarWifis(wifis: List<Wifi>) {
            val arquivo = File(baseContext.getExternalFilesDir(null), ARQUIVO_MAPEAMENTO)
            observador.atualizarArquivo(arquivo)

            Log.d("wifimapper", "gravando informações sobre '${wifis.size}' wifis detectados")

            val arquivoExiste = arquivo.exists() && arquivo.length() > 0
            FileOutputStream(arquivo, arquivoExiste).bufferedWriter(charset = Charsets.UTF_8).use { escritor ->
                if (!arquivoExiste) {
                    escritor.write("ssid;bssid;frequencia;intensidade;capacidades;latitude;longitude;dataHora")
                    escritor.newLine()
                }

                wifis.forEach { wifi ->
                    val linha = listOf(
                        wifi.ssid,
                        wifi.bssid,
                        wifi.frequencia.toString(),
                        wifi.intensidadeSinal.toString(),
                        wifi.capacidades,
                        wifi.latitude?.toString() ?: "",
                        wifi.longitude?.toString() ?: "",
                        wifi.dataHora.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"))
                    ).joinToString(";") { valor ->
                        "\"${valor.replace("\"", "\"\"")}\""
                    }

                    escritor.write(linha)
                    escritor.newLine()
                }

                escritor.flush()
            }
        }
    }

    private lateinit var executor: Executor

    override fun onCreate() {
        super.onCreate()

        executor = Executor(Looper.getMainLooper())

        criarCanalNotificacao()
        startForeground(1, criarNotificacao())
    }

    private fun criarCanalNotificacao() {
        val canal = NotificationChannel(
            ID_CANAL,
            "mapeamento wifi",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "mapeando wifis"
        }

        val gerenciador = getSystemService(NotificationManager::class.java)
        gerenciador.createNotificationChannel(canal)
    }

    private fun criarNotificacao(): Notification {
        val construtor = Notification.Builder(this, ID_CANAL)

        return construtor
            .setContentTitle("wifimapper")
            .setContentText("mapeando wifis")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        executor.iniciar()

        return START_STICKY
    }

    override fun onDestroy() {
        executor.interromper()

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
