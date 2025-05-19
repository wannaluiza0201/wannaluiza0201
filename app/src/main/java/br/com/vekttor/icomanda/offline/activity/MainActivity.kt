package br.com.vekttor.icomanda.offline.activity

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import br.com.vekttor.icomanda.offline.dado.dto.QrcodeServidor
import br.com.vekttor.icomanda.offline.utilitario.AndroidId
import br.com.vekttor.icomanda.offline.utilitario.Rede
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import com.google.gson.Gson
import com.google.zxing.integration.android.IntentIntegrator
import com.google.zxing.integration.android.IntentResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    private lateinit var dbOperacoes: DBOperacoes
    private lateinit var btnEscanear: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dbOperacoes = DBOperacoes(this)
        btnEscanear = findViewById(R.id.btn_scan)

        TextToasts.long(this, R.string.scan_qrcode)

        lifecycleScope.launch {
            inserirDadosSessao()
        }

        btnEscanear.setOnClickListener {
            iniciarEscaneamentoQr()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == Activity.RESULT_OK) {
            val resultado: IntentResult =
                IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
            resultado.contents?.let {
                tratarResultadoQr(it)
            } ?: TextToasts.long(this, R.string.invalid_qrcode)
        }
    }

    private fun iniciarEscaneamentoQr() {
        val scanner = IntentIntegrator(this).apply {
            setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)
            setBeepEnabled(true)
        }
        scanner.initiateScan()
    }

    private suspend fun inserirDadosSessao() {
        withContext(Dispatchers.IO) {
            dbOperacoes.inserirSessao(
                url = getString(R.string.icomanda),
                nomeFantasia = getString(R.string.icomanda),
                razaoSocial = getString(R.string.icomanda),
                cnpj = getString(R.string.icomanda),
                token = getString(R.string.icomanda),
                usuario = getString(R.string.icomanda),
                senha = getString(R.string.icomanda),
                androidId = AndroidId.buscar(this@MainActivity),
                codigoAtivacao = "iComanda"
            )
        }
    }

    private fun tratarResultadoQr(valorQr: String) {
        val qrConvertido = Gson().fromJson(valorQr, QrcodeServidor::class.java)
        var urlAjustada = qrConvertido.ipServidor
        if (!urlAjustada.endsWith("/")) {
            urlAjustada += "/"
        }

        lifecycleScope.launch {
            if (verificarUrlServico(urlAjustada)) {
                atualizarUrlENavegar(qrConvertido, urlAjustada, "0")
            } else TextToasts.long(this@MainActivity, R.string.server_not_response)
        }
    }

    private suspend fun atualizarUrlENavegar(
        qrConvertido: QrcodeServidor, urlAjustada: String, codigo: String
    ) {
        withContext(Dispatchers.IO) {
            dbOperacoes.atualizarDadosSessao(novaUrl = urlAjustada)
            dbOperacoes.atualizarDadosSessao(novoNomeFantasia = qrConvertido.nomeFantasia)
            dbOperacoes.atualizarDadosSessao(novoRazaoSocial = qrConvertido.nome)
            dbOperacoes.atualizarDadosSessao(codigoAtivacao = codigo)
        }
        TextToasts.long(this, R.string.online_server)
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    private suspend fun verificarUrlServico(url: String): Boolean {
        return withContext(Dispatchers.IO) {
            Rede.urlEvalida(url)
        }
    }
}

