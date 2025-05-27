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

// Atividade principal que gerencia o escaneamento do QR Code e o início da sessão
class MainActivity : AppCompatActivity() {

    private lateinit var dbOperacoes: DBOperacoes      // Classe de operações com o banco de dados
    private lateinit var btnEscanear: Button           // Botão para iniciar o escaneamento do QR Code

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)         // Define o layout da tela

        dbOperacoes = DBOperacoes(this)         // Inicializa a classe de banco de dados
        btnEscanear = findViewById(R.id.btn_scan)      // Referencia o botão de escanear

        TextToasts.long(this, R.string.scan_qrcode)    // Exibe uma mensagem solicitando o scan do QR Code

        // Inicia a inserção de dados da sessão de forma assíncrona
        lifecycleScope.launch {
            inserirDadosSessao()
        }

        // Define ação do botão de escanear QR Code
        btnEscanear.setOnClickListener {
            iniciarEscaneamentoQr()
        }
    }

    // Trata o resultado retornado após o escaneamento do QR Code
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == Activity.RESULT_OK) {
            val resultado: IntentResult =
                IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
            resultado.contents?.let {
                tratarResultadoQr(it)                   // Trata o QR Code se houver conteúdo
            } ?: TextToasts.long(this, R.string.invalid_qrcode) // Exibe erro caso o QR esteja vazio
        }
    }

    // Função que inicia o processo de escaneamento do QR Code
    private fun iniciarEscaneamentoQr() {
        val scanner = IntentIntegrator(this).apply {
            setDesiredBarcodeFormats(IntentIntegrator.QR_CODE) // Define o tipo de código a ser lido
            setBeepEnabled(true)                               // Habilita som de beep ao escanear
        }
        scanner.initiateScan() // Inicia o scanner
    }

    // Insere dados padrão da sessão no banco de dados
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
                codigoAtivacao = getString(R.string.icomanda)
            )
        }
    }

    // Trata o conteúdo do QR Code, convertendo para objeto e validando URL
    private fun tratarResultadoQr(valorQr: String) {
        val qrConvertido = Gson().fromJson(valorQr, QrcodeServidor::class.java) // Converte JSON em objeto
        var urlAjustada = qrConvertido.ipServidor

        // Garante que a URL termina com "/"
        if (!urlAjustada.endsWith("/")) {
            urlAjustada += "/"
        }

        // Verifica se a URL do servidor está acessível
        lifecycleScope.launch {
            if (verificarUrlServico(urlAjustada)) {
                atualizarUrlENavegar(qrConvertido, urlAjustada, "0")
            } else {
                TextToasts.long(this@MainActivity, R.string.server_not_response)
            }
        }
    }

    // Atualiza dados da sessão com os valores do QR Code e navega para a tela de login
    private suspend fun atualizarUrlENavegar(
        qrConvertido: QrcodeServidor, urlAjustada: String, codigo: String
    ) {
        withContext(Dispatchers.IO) {
            dbOperacoes.atualizarDadosSessao(novaUrl = urlAjustada)
            dbOperacoes.atualizarDadosSessao(novoNomeFantasia = qrConvertido.nomeFantasia)
            dbOperacoes.atualizarDadosSessao(novoRazaoSocial = qrConvertido.nome)
            dbOperacoes.atualizarDadosSessao(codigoAtivacao = codigo)
        }
        TextToasts.long(this, R.string.online_server) // Exibe mensagem de servidor online

        // Inicia a próxima tela (Login) e finaliza a atual
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    // Verifica se a URL do servidor é válida
    private suspend fun verificarUrlServico(url: String): Boolean {
        return withContext(Dispatchers.IO) {
            Rede.urlEvalida(url)
        }
    }
}