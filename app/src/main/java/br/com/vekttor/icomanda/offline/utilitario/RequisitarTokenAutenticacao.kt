package br.com.vekttor.icomanda.offline.utilitario

import android.content.Context
import android.widget.Toast
import br.com.vekttor.icomanda.offline.dado.api.ClienteRetrofit
import br.com.vekttor.icomanda.offline.dado.api.ServicoApiIcomanda
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import br.com.vekttor.icomanda.offline.dado.dto.Login
import br.com.vekttor.icomanda.offline.dado.dto.LoginRespostaOk
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.withContext
import retrofit2.Response

// Classe responsável por requisitar e atualizar o token de autenticação via API
class RequisitarTokenAutenticacao(private val context: Context) {

    // Acesso ao banco de dados local (SQLite)
    var dbOperacoes = DBOperacoes(context)

    // Função suspensa que requisita um novo token a partir das credenciais salvas no banco
    suspend fun novoToken(): String? {
        // Busca o usuário e a senha da tabela de sessão
        val login = dbOperacoes.buscarValorTabelaColuna<String>(
            DBConstantes.TABELA_SESSAO, DBConstantes.COLUNA_SESSAO_USUARIO
        )

        val password = dbOperacoes.buscarValorTabelaColuna<String>(
            DBConstantes.TABELA_SESSAO, DBConstantes.COLUNA_SESSAO_SENHA
        )

        val valorToken: String?

        // Se usuário e senha não forem nulos, realiza o login
        if (login != null && password != null) {
            // Cria o objeto de login com usuário, senha e Android ID
            val loginDados = Login(login, password, AndroidId.buscar(context))

            // Cria a instância do Retrofit já autenticada com dados atuais
            val servicoRetrofit: ServicoApiIcomanda = ClienteRetrofit.create(context)

            // Chama a API de login passando os dados
            val response: Response<JsonObject> = servicoRetrofit.login(loginDados)

            // Verifica se o login foi bem-sucedido (HTTP 200 e corpo não nulo)
            if (response.code() == 200 && response.body() != null) {
                // Converte o JSON de resposta para o objeto LoginRespostaOk
                val loginResposta = Gson().fromJson(response.body(), LoginRespostaOk::class.java)

                // Extrai o token da resposta
                valorToken = loginResposta.token

                // Atualiza o token no banco de dados local
                atualizarTokenNoBanco(valorToken)

                return valorToken
            } else {
                // Se falhar, mostra mensagem de erro (provavelmente 401 - Unauthorized)
                Toast.makeText(
                    context, "401 - FAÇA LOGIN NOVAMENTE", Toast.LENGTH_SHORT
                ).show()
            }
        }

        // Retorna null caso não consiga gerar o token
        return null
    }

    // Atualiza o token no banco de dados local de forma assíncrona
    private suspend fun atualizarTokenNoBanco(token: String) {
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            dbOperacoes.atualizarDadosSessao(novoToken = token)
        }
    }
}
