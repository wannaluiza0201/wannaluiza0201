package br.com.vekttor.icomanda.offline.utilitario

import android.content.Context
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.dto.DataHoraResposta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object ObterDataHora {

    fun dataHoraAtual(): String {
        val formato = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale("pt", "BR"))
        val date = Date()
        return formato.format(date)
    }

    fun calcularTempoDecorrido(dataHoraParaCalcular: String): String {
        val formato = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale("pt", "BR"))
        val dataAlteracao: Date? = formato.parse(dataHoraParaCalcular)
        val dataAtual = Date()
        val diferencaMillis = dataAtual.time - (dataAlteracao?.time ?: 0)
        val horas = TimeUnit.MILLISECONDS.toHours(diferencaMillis)
        val minutos = TimeUnit.MILLISECONDS.toMinutes(diferencaMillis) % 60

        return "%02d:%02d".format(horas, minutos)
    }

    suspend fun dataHoraServidor(context: Context): DataHoraResposta {
        val dataHoraServidor = BuscarFormatarDadosApi.buscarDataHoraServidor(context)
        dataHoraServidor.dados.let { dataHora ->
            return dataHora!!
        }
    }
}

