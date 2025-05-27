package br.com.vekttor.icomanda.offline.fragmento

import android.app.AlertDialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.dto.BotaoDialogo

object DialogGenerico {

    /**
     * Exibe um diálogo customizável com título opcional, corpo obrigatório e botões dinâmicos.
     *
     * @param contexto Contexto da activity ou fragment.
     * @param titulo Título opcional do diálogo.
     * @param corpo Texto obrigatório da mensagem.
     * @param permiteFechar Define se o diálogo pode ser fechado tocando fora dele ou com o botão "voltar".
     * @param botoes Lista de botões com texto e ação associada. Por padrão, exibe apenas um botão "Ok".
     */

    fun exibir(
        contexto: Context,
        titulo: String? = null,
        corpo: String,
        permiteFechar: Boolean = false,
        botoes: List<BotaoDialogo> = listOf(
            BotaoDialogo(contexto.getString(R.string.Ok)) // botão padrão se nenhum for passado
        )
    ) {
        // Infla o layout customizado do diálogo
        val view = LayoutInflater.from(contexto).inflate(R.layout.dialog_generico, null)

        val txtTitulo = view.findViewById<TextView>(R.id.txt_titulo)
        val txtMensagem = view.findViewById<TextView>(R.id.txt_mensagem)

        // Configura o título (visível apenas se não for nulo ou vazio)
        if (!titulo.isNullOrBlank()) {
            txtTitulo.text = titulo
            txtTitulo.visibility = View.VISIBLE
        } else {
            txtTitulo.visibility = View.GONE
        }

        // Define o corpo da mensagem
        txtMensagem.text = corpo

        // Cria o AlertDialog com o layout customizado
        val dialog = AlertDialog.Builder(contexto)
            .setView(view)
            .setCancelable(permiteFechar)
            .create()

        // Referência ao layout onde os botões serão inseridos dinamicamente
        val layoutBotoes = view.findViewById<LinearLayout>(R.id.layout_botoes)
        layoutBotoes.removeAllViews()

        // Adiciona os botões informados dinamicamente
        botoes.forEach { botao ->
            val button = Button(contexto).apply {
                text = botao.texto
                setOnClickListener {
                    botao.aoClicar?.invoke()
                    dialog.dismiss() // Fecha o diálogo após clicar
                }
            }
            layoutBotoes.addView(button)
        }

        // Exibe o diálogo
        dialog.show()
    }
}
