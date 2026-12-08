package br.com.wifimapper

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import android.app.Activity
import java.io.File

class AtividadePrincipal : Activity(), ObservadorMapeamento {

    private lateinit var textoSituacao: TextView
    private lateinit var textoTotalWifi: TextView
    private lateinit var textoLatitude: TextView
    private lateinit var textoLongitude: TextView
    private lateinit var textoArquivo: TextView

    private val codigoSolicitacaoPermissoes = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.atividade_principal)

        textoSituacao = findViewById(R.id.textoSituacao)
        textoTotalWifi = findViewById(R.id.textoTotalWifi)
        textoLatitude = findViewById(R.id.textoLatitude)
        textoLongitude = findViewById(R.id.textoLongitude)
        textoArquivo = findViewById(R.id.textoArquivo)

        findViewById<Button>(R.id.botaoIniciar).setOnClickListener {
            iniciarComPermissoes()
        }

        findViewById<Button>(R.id.botaoInterromper).setOnClickListener {
            interromperMapeamento()
        }

        atualizarInterface(false)
    }

    private fun iniciarComPermissoes() {
        val permissoes = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        permissoes.add(Manifest.permission.POST_NOTIFICATIONS)

        val pendentes = permissoes.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }

        if (pendentes.isNotEmpty()) {
            requestPermissions(pendentes.toTypedArray(), codigoSolicitacaoPermissoes)
        } else {
            iniciarMapeamento()
        }
    }

    private fun iniciarMapeamento() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(
                this,
                "A localização precisa é necessária para mapear as redes.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        ServicoMapeamento.observador = this
        val servico = Intent(this, ServicoMapeamento::class.java)
        startForegroundService(servico)

        atualizarInterface(true)
    }

    private fun interromperMapeamento() {
        stopService(Intent(this, ServicoMapeamento::class.java))
        atualizarInterface(false)
    }

    private fun atualizarInterface(ativo: Boolean) {
        textoSituacao.text = if (ativo) "Situação: ATIVO" else "Situação: INATIVO"
        findViewById<Button>(R.id.botaoIniciar).isEnabled = !ativo
        findViewById<Button>(R.id.botaoInterromper).isEnabled = ativo
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == codigoSolicitacaoPermissoes) {
            val localizacaoConcedida =
                checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED

            if (localizacaoConcedida) {
                iniciarMapeamento()
            } else {
                Toast.makeText(
                    this,
                    "Permissão de localização não concedida.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    @SuppressLint("SetTextI18n")
    override fun atualizarGeolocalizacao(latitude: Double, longitude: Double) {
        textoLatitude.text = "Latitude: $latitude"
        textoLongitude.text = "Longitude: $longitude"
    }

    @SuppressLint("SetTextI18n")
    override fun atulizarEscaneamentoWifis(wifis: List<Wifi>) {
        textoTotalWifi.text = "Wifi encontrados: ${wifis.size}"
    }

    @SuppressLint("SetTextI18n")
    override fun atualizarArquivo(arquivo: File) {
        textoArquivo.text = "Arquivo: ${arquivo.absolutePath}"
    }

}
