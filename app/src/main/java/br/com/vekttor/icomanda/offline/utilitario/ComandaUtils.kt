package br.com.vekttor.icomanda.offline.utilitario

import android.content.Context
import android.widget.EditText
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.api.ClienteRetrofit
import br.com.vekttor.icomanda.offline.dado.dto.ComandaPostPut
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object ComandaUtils {

    /**
     * Atualiza os dados da comanda via API usando Retrofit.
     * Executa a atualização apenas se o código da comanda for válido (>0).
     *
     * @param context Contexto para exibir mensagens e criar o Retrofit.
     * @param codigoComanda Identificador da comanda que será atualizada.
     * @param comandaPostPut Dados da comanda para envio no corpo da requisição.
     */
    suspend fun atualizarComandaApi(
        context: Context,
        codigoComanda: Int,
        comandaPostPut: ComandaPostPut
    ) {
        if (codigoComanda > 0) {
            try {
                // Cria a instância do serviço Retrofit para chamar a API
                val servicoRetrofit = ClienteRetrofit.create(context)

                // Chama o endpoint de atualização da comanda
                servicoRetrofit.atualizarComanda(codigoComanda, comandaPostPut)

            } catch (e: Exception) {
                // Em caso de erro, imprime o stacktrace e mostra um toast de erro
                e.printStackTrace()
                TextToasts.long(context, R.string.erro_ao_atualizar_comanda)
            }
        }
    }

    /**
     * Atualiza o nome do cliente ou número de pessoas na comanda, se houver alterações.
     * Invoca a API para salvar esses dados.
     *
     * @param context Contexto da aplicação/activity.
     * @param codigoComanda Código identificador da comanda.
     * @param editNomeCliente EditText contendo o nome do cliente.
     * @param editNumeroClientes EditText contendo a quantidade de pessoas.
     */
    fun atualizarNomeOuPessoas(
        context: Context,
        codigoComanda: Int,
        editNomeCliente: EditText,
        editNumeroClientes: EditText
    ) {
        if (codigoComanda > 0) {
            // Obtém o texto do nome e o número de pessoas do campo
            val nome = editNomeCliente.text.toString().trim()
            val pessoas = editNumeroClientes.text.toString().toIntOrNull()

            // Se nome não estiver vazio ou pessoas for número válido maior que zero
            if (nome.isNotEmpty() || (pessoas != null && pessoas > 0)) {
                // Inicia coroutine para atualizar a comanda na API em background
                CoroutineScope(Dispatchers.Main).launch {
                    atualizarComandaApi(
                        context,
                        codigoComanda,
                        ComandaPostPut(
                            null, null, nome, null,
                            pessoas, null, emptyList()
                        )
                    )
                }
            }
        }
    }

    /**
     * Busca os dados específicos da comanda (nome do cliente e número de pessoas)
     * e preenche os campos EditText correspondentes na UI.
     *
     * @param context Contexto da aplicação/activity.
     * @param codigoComanda Código da comanda para buscar os dados.
     * @param editNomeCliente EditText onde será preenchido o nome do cliente.
     * @param editNumeroClientes EditText onde será preenchido o número de pessoas.
     */
    suspend fun buscarEPreencherComanda(
        context: Context,
        codigoComanda: Int,
        editNomeCliente: EditText,
        editNumeroClientes: EditText
    ) {
        if (codigoComanda > 0) {
            try {
                // Faz a chamada para buscar os campos "nome_cliente" e "pessoas" da comanda
                val resposta = BuscarFormatarDadosApi.buscarCamposEspecificosComanda(
                    context = context,
                    comandaId = codigoComanda,
                    campos = listOf("nome_cliente", "pessoas")
                )

                // Obtém o JSON da comanda
                val comandaJson: JsonObject? = resposta.dados?.getAsJsonObject("comanda")

                // Se existir nome_cliente e não for vazio, preenche o EditText do nome
                comandaJson?.get("nome_cliente")?.asString?.let {
                    if (it.isNotBlank()) editNomeCliente.setText(it)
                }

                // Se existir pessoas e for maior que zero, preenche o EditText de pessoas
                comandaJson?.get("pessoas")?.asInt?.let {
                    if (it > 0) editNumeroClientes.setText(it.toString())
                }

            } catch (e: Exception) {
                // Imprime o erro caso algo falhe na requisição ou no parsing
                e.printStackTrace()
            }
        }
    }
}