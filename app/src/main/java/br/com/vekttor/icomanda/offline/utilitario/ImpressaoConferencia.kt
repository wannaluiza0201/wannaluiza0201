package br.com.vekttor.icomanda.offline.utilitario

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import br.com.vekttor.icomanda.offline.dado.dto.ComandaResCabecalho
import br.com.vekttor.icomanda.offline.dado.dto.ComandaResItem
import br.com.vekttor.icomanda.offline.dado.dto.ComandaResposta

object ImpressaoConferencia {

    // Função principal que gera a imagem do recibo com base nos dados da comanda
    suspend fun processarArquivo(
        context: Context,
        empresaNome: String,
        logo: Bitmap?,
        comandaBuscada: ComandaResposta,
        imprimeItensZerados: Boolean
    ): Bitmap {
        val imagemRecibo = gerarImagemRecibo(
            logo,
            escreverEmpresaNome(logo != null, empresaNome),
            escreverMesaOuBalcao(comandaBuscada.comanda),
            escreverComandaCabecalho(comandaBuscada.comanda),
            escreverItens(comandaBuscada.comanda.itens, imprimeItensZerados),
            escreverSubtotalDados(comandaBuscada.comanda),
            escreverTotal(comandaBuscada.comanda),
            escreverRodape(context, comandaBuscada.comanda),
        )
        return imagemRecibo
    }

    // Escreve o nome da empresa no cabeçalho, incluindo aviso sobre a logo
    private fun escreverEmpresaNome(logo: Boolean, empresaNome: String): String {
        return if (logo) """
            $empresaNome
            Conferências
            """.trimIndent()
        else """
            INSIRA SUA LOGO AQUI
            -----------------------------------------------
            $empresaNome
            Conferências
            """.trimIndent()
    }

    // Define se a comanda é mesa, balcão ou check-in
    private fun escreverMesaOuBalcao(comandaCabecalho: ComandaResCabecalho): String {
        return if (comandaCabecalho.tipoComanda == "checkin") """
            Check-in: ${comandaCabecalho.sequencia}
        """.trimIndent()
        else if (comandaCabecalho.tipoComanda == "balcao") """
             Balcão: ${comandaCabecalho.sequencia}
             """.trimIndent()
        else """
            Mesa: ${comandaCabecalho.mesa}
            """.trimIndent()
    }

    // Gera cabeçalho da comanda com observações e código
    private fun escreverComandaCabecalho(comandaCabecalho: ComandaResCabecalho): String {
        return """
            *** Sem valor fiscal ***
            Obs: ${comandaCabecalho.obs}
            Seq: ${comandaCabecalho.sequencia}   Cod: ${comandaCabecalho.id}
             _________________________________________
            """.trimIndent()
    }

    // Formata e escreve todos os itens da comanda, incluindo adicionais e observações
    private fun escreverItens(itens: List<ComandaResItem>, imprimeItensZerados: Boolean): String {
        val larguraTotal = 47
        val larguraQtd = 4
        val larguraEspaco = 2
        val larguraProduto = 38
        val larguraValor = 10
        val larguraProdutoAdicional = 33
        val limiteNome = 20

        val cabecalho = String.format(
            "%-${larguraQtd}s%-${larguraEspaco}s%-${larguraProduto}s%${larguraValor}s",
            "Qtd", "", "Produto", "Total"
        )

        val separador = "-".repeat(larguraTotal)

        // Filtra itens com preço zero se necessário
        val itensFiltrados = itens.mapNotNull { item ->
            val adicionaisFiltrados =
                item.adicionais?.filter { imprimeItensZerados || it.produto.precoVenda > 0 }
            val produtoValido = imprimeItensZerados || item.produto.precoVenda > 0

            if (produtoValido || !adicionaisFiltrados.isNullOrEmpty()) {
                item.copy(adicionais = adicionaisFiltrados)
            } else null
        }

        // Formata os itens linha por linha
        val itensFormatados = itensFiltrados.flatMap { item ->
            val linhas = mutableListOf<String>()

            val quantidade = ValoresUteis.formatarComoIntOuFracao(item.quantidade.toDouble(), true)
            val produtoNome = item.produto.nome
            val precoProduto = "R$ %.2f".format(item.produto.precoVenda)

            // Se o nome do produto for muito grande, quebra em duas linhas
            if (produtoNome.length > limiteNome) {
                linhas.add(
                    String.format(
                        "%-${larguraQtd}s%-${larguraEspaco}s%-${larguraProduto + larguraValor}s",
                        quantidade, "", produtoNome
                    )
                )
                linhas.add(" ".repeat(larguraTotal - precoProduto.length) + precoProduto)
            } else {
                linhas.add(
                    String.format(
                        "%-${larguraQtd}s%-${larguraEspaco}s%-${larguraProduto}s%${larguraValor}s",
                        quantidade, "", produtoNome, precoProduto
                    )
                )
            }

            // Adiciona observação do item (se houver)
            item.obs?.let {
                if (it.isNotEmpty()) {
                    val obsFormatada = "Obs: $it"
                    linhas.add(
                        String.format(
                            "%-${larguraQtd}s%-${larguraEspaco}s%-${larguraProduto}s%${larguraValor}s",
                            "", "", obsFormatada, ""
                        )
                    )
                }
            }

            // Adiciona os adicionais formatados
            item.adicionais?.forEach { adicional ->
                val quantidadeAdicional =
                    ValoresUteis.formatarComoIntOuFracao(adicional.quantidade.toDouble())
                val precoAdicional = "R$ %.2f".format(adicional.produto.precoVenda)
                val adicionalNomeComFaccao = "$quantidadeAdicional ${adicional.produto.nome}"

                if (adicionalNomeComFaccao.length > limiteNome) {
                    linhas.add(
                        String.format(
                            "%-${larguraQtd}s%-${larguraEspaco}s%-" +
                                    "${larguraProdutoAdicional + larguraValor}s",
                            "", "", adicionalNomeComFaccao
                        )
                    )
                    linhas.add(" ".repeat(larguraTotal - precoAdicional.length) + precoAdicional)
                } else {
                    linhas.add(
                        String.format(
                            "%-${larguraQtd}s%-${larguraEspaco}s%-" +
                                    "${larguraProdutoAdicional}s%${larguraValor}s",
                            "", "", adicionalNomeComFaccao, precoAdicional
                        )
                    )
                }

                // Adiciona observação do adicional (se houver)
                if (!adicional.obs.isNullOrBlank()) {
                    val obsAdicional = "Obs: ${adicional.obs}"
                    linhas.add(
                        String.format(
                            "%-${larguraQtd}s%-${larguraEspaco}s%-" +
                                    "${larguraProdutoAdicional}s%${larguraValor}s",
                            "", "", obsAdicional, ""
                        )
                    )
                }
            }

            linhas
        }

        // Junta tudo em uma única string formatada
        return buildString {
            appendLine(cabecalho)
            appendLine(separador)
            itensFormatados.forEach { linha ->
                appendLine(linha)
            }
        }
    }

    // Escreve subtotal, tempo decorrido, descontos, serviço, couvert, etc.
    fun escreverSubtotalDados(comanda: ComandaResCabecalho): String {
        val tempoDecorrido = ObterDataHora.calcularTempoDecorrido(comanda.abertura)
        val totalPorPessoa =
            if (comanda.pessoas > 1) comanda.total / comanda.pessoas else comanda.total

        val subtotalTemplate = """
            _________________________________________
        Itens: ${comanda.itens.size}                    Subtotal: R${'$'} %.2f
        Pessoas: ${comanda.pessoas.toInt()}                  Serviço: R${'$'} %.2f
        Tempo: $tempoDecorrido             Desconto: R${'$'} %.2f
        Valor por pessoa: R${'$'} %.2f
        %s
        _________________________________________
    """.trimIndent()

        // Se houver couvert, adiciona informação
        val couvertText = if (comanda.couvert > 0) {
            "Couvert (R${'$'} %.2f) R${'$'} %.2f".format(
                comanda.couvert / comanda.pessoas,
                comanda.couvert
            )
        } else ""

        return subtotalTemplate.format(
            comanda.subtotal,
            comanda.tax,
            comanda.desconto,
            totalPorPessoa,
            couvertText
        )
    }

    // Exibe o total final
    fun escreverTotal(comanda: ComandaResCabecalho): String {
        return """
            Total: R${'$'} %.2f
            """.trimIndent().format(comanda.total)
    }

    // Gera rodapé com nome do cliente, senha e data/hora atual
    suspend fun escreverRodape(context: Context, comanda: ComandaResCabecalho): String {
        return """
            -----------------------------------------------
            Nome: ${comanda.nomeCliente}
            Senha: ${comanda.senhaAleatoria}
            ${DataHoraServidor(context)}
            """.trimIndent()
    }

    // Obtém data e hora formatadas do servidor
    private suspend fun DataHoraServidor(context: Context): String {
        return ObterDataHora.dataHoraServidor(context).let { dataHora ->
            "${dataHora.data} às ${dataHora.hora}"
        }
    }

    // Enum para definir alinhamento de texto
    enum class Alinhamento {
        ESQUERDA, CENTRO, DIREITA
    }

    // Gera uma imagem (bitmap) a partir de um texto formatado
    private fun gerarImagemTexto(
        texto: String,
        tamanhoFonte: Float,
        largura: Int,
        alinhamento: Alinhamento
    ): Bitmap {
        val textPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = tamanhoFonte
            isAntiAlias = true
            typeface = Typeface.DEFAULT_BOLD
        }

        val layoutAlignment = when (alinhamento) {
            Alinhamento.ESQUERDA -> Layout.Alignment.ALIGN_NORMAL
            Alinhamento.CENTRO -> Layout.Alignment.ALIGN_CENTER
            Alinhamento.DIREITA -> Layout.Alignment.ALIGN_OPPOSITE
        }

        // Constrói o layout do texto com base nas configurações
        val layout = StaticLayout.Builder.obtain(texto, 0, texto.length, textPaint, largura)
            .setAlignment(layoutAlignment)
            .setLineSpacing(0f, 1.2f)
            .setIncludePad(false)
            .build()

        // Cria o bitmap e desenha o texto sobre ele
        val bitmap = Bitmap.createBitmap(largura, layout.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        layout.draw(canvas)

        return bitmap
    }

    // Junta todas as imagens (logo, textos) em um único bitmap final
    private fun gerarImagemRecibo(
        logo: Bitmap?,
        textoEmpresaNome: String,
        textoMesaOuBalcao: String,
        textoComandaCabecalho: String,
        textoItens: String,
        textoSubtotalDados: String,
        textoTotal: String,
        textoRodape: String,
    ): Bitmap {
        val largura = 378
        val bitmaps = listOfNotNull(
            // Centraliza e insere a logo (se houver)
            logo?.let {
                val x = (largura - it.width) / 2
                Bitmap.createBitmap(largura, it.height, Bitmap.Config.ARGB_8888).apply {
                    val canvas = Canvas(this)
                    canvas.drawColor(Color.WHITE)
                    canvas.drawBitmap(it, x.toFloat(), 0f, null)
                }
            },
            gerarImagemTexto(textoEmpresaNome, 20f, largura, Alinhamento.CENTRO),
            gerarImagemTexto(textoMesaOuBalcao, 36f, largura, Alinhamento.CENTRO),
            gerarImagemTexto(textoComandaCabecalho, 20f, largura, Alinhamento.CENTRO),
            gerarImagemTexto(textoItens, 20f, largura, Alinhamento.DIREITA),
            gerarImagemTexto(textoSubtotalDados, 20f, largura, Alinhamento.DIREITA),
            gerarImagemTexto(textoTotal, 20f, largura, Alinhamento.DIREITA),
            gerarImagemTexto(textoRodape, 20f, largura, Alinhamento.CENTRO)
        )

        // Calcula a altura total da imagem final
        val alturaTotal = bitmaps.sumOf { it.height } + (bitmaps.size - 1) * 10
        val bitmapFinal = Bitmap.createBitmap(largura, alturaTotal, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmapFinal)
        canvas.drawColor(Color.WHITE)

        // Desenha cada parte (logo e textos) na imagem final
        var alturaAtual = 0
        bitmaps.forEach { bitmap ->
            canvas.drawBitmap(bitmap, 0f, alturaAtual.toFloat(), null)
            alturaAtual += bitmap.height + 10
        }

        return bitmapFinal
    }
}
