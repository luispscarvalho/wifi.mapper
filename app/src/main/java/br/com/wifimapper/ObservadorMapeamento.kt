package br.com.wifimapper

import java.io.File

interface ObservadorMapeamento {

    fun atualizarGeolocalizacao(latitude: Double, longitude: Double)

    fun atulizarEscaneamentoWifis(wifis: List<Wifi>)

    fun atualizarArquivo(arquivo: File)

}

