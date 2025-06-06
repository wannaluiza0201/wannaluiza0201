package br.com.vekttor.icomanda.offline.utilitario

import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.LeadingMarginSpan
import br.com.vekttor.icomanda.offline.dado.dto.ComandaResItem
import br.com.vekttor.icomanda.offline.dado.dto.ItensAgrupados
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.math.BigDecimal

object ValoresUteis {

    /**
     * Converte uma lista genérica (`List<*>`) em uma lista do tipo específico `T`,
     * filtrando apenas os elementos que são instâncias de `T`.
     *
     * @param anyList Lista genérica de elementos.
     * @return Lista contendo apenas os elementos do tipo `T`.
     */
    inline fun <reified T> fromAnyList(anyList: List<*>): List<T> {
        return anyList.filterIsInstance<T>()
    }

    /**
     * Converte uma lista tipada em uma lista genérica (`List<*>`).
     * Aqui é basicamente um cast que mantém os elementos.
     *
     * @param list Lista tipada de elementos `T`.
     * @return Lista genérica de elementos.
     */
    inline fun <reified T> toAnyList(list: List<T>): List<*> {
        return list
    }

    /**
     * Converte uma lista de objetos do tipo `T` em um JsonObject,
     * onde cada elemento da lista vira uma propriedade do JSON,
     * indexada pela posição do item na lista.
     *
     * @param list Lista de objetos a serem convertidos em JSON.
     * @return JsonObject representando a lista.
     */
    inline fun <reified T> listToJsonObject(list: List<T>): JsonObject {
        val jsonObject = JsonObject()
        list.forEachIndexed { index, item ->
            jsonObject.add(index.toString(), Gson().toJsonTree(item))
        }
        return jsonObject
    }

    /**
     * Extrai o primeiro número float encontrado em uma string, usando expressão regular.
     *
     * @param texto String que pode conter um número float.
     * @return Float encontrado ou null se não encontrar.
     */
    fun extrairFloatDaString(texto: String): Float? {
        val regex = Regex("[-+]?[0-9]*\\.?[0-9]+([eE][-+]?[0-9]+)?")
        val resultado = regex.find(texto)
        return resultado?.value?.toFloat()
    }

    /**
     * Converte um número float para inteiro caso não tenha parte decimal,
     * caso contrário retorna o float original.
     *
     * @param numero Número float a ser convertido.
     * @return Int se número inteiro, ou Float caso contrário.
     */
    fun transformaFloatEmInteiro(numero: Float): Any {
        return if (numero % 1.0 == 0.0) numero.toInt()
        else numero
    }

    /**
     * Agrupa itens de uma lista de `ComandaResItem` para visualização,
     * somando quantidades e valores dos produtos principais e seus adicionais.
     *
     * @param itens Lista de itens da comanda.
     * @return Lista de `ItensAgrupados` com resumo formatado para exibição.
     */
    fun agrupandoItensParaVisualizacao(itens: List<ComandaResItem>): List<ItensAgrupados> {
        val mapPai = mutableMapOf<String, Pair<BigDecimal, Float>>() // Agrupa produtos principais
        val mapFilho =
            mutableMapOf<String, MutableMap<String, Pair<BigDecimal, Float>>>() // Agrupa adicionais

        for (itemPai in itens) {
            val nome = itemPai.produto.nome
            val quantidade = BigDecimal(itemPai.quantidade.toString())
            val valorTotal = itemPai.valor_t

            // Soma quantidades e valores se o produto já estiver no mapa
            if (mapPai.containsKey(nome)) {
                val existing = mapPai[nome]!!
                val updatedQuantidade = existing.first + quantidade
                val updatedValorTotal = existing.second + valorTotal
                mapPai[nome] = Pair(updatedQuantidade, updatedValorTotal)
            } else {
                mapPai[nome] = Pair(quantidade, valorTotal)
            }

            val additional = itemPai.adicionais ?: emptyList()

            // Agrupa adicionais do produto, somando quantidades e valores
            if (additional.isNotEmpty()) {
                if (!mapFilho.containsKey(nome)) mapFilho[nome] = mutableMapOf()
                for (itemChild in additional) {
                    val childNome = itemChild.produto.nome
                    val childQuantidade = BigDecimal(itemChild.quantidade.toString())
                    val childValorTotal = itemChild.valor_t
                    if (mapFilho[nome]!!.containsKey(childNome)) {
                        val existingChild = mapFilho[nome]!![childNome]!!
                        val updatedChildQuantidade = existingChild.first + childQuantidade
                        val updatedChildValorTotal = existingChild.second + childValorTotal
                        mapFilho[nome]!![childNome] = Pair(
                            updatedChildQuantidade, updatedChildValorTotal
                        )
                    } else mapFilho[nome]!![childNome] = Pair(childQuantidade, childValorTotal)
                }
            }
        }

        val result = mutableListOf<ItensAgrupados>()

        // Cria a lista final formatada com produtos principais e seus adicionais
        for ((nome, pair) in mapPai) {
            val (quantidade, valorTotal) = pair

            val itemFatherString = "${
                formatarComoIntOuFracao(
                    quantidade.toDouble(), true
                )
            } $nome R$ ${"%.2f".format(valorTotal)}"

            val childItems = mapFilho[nome]?.entries
                ?.joinToString("\n") { (childNome, childPair) ->
                    val (childQuantidade, childValorTotal) = childPair
                    "+ ${
                        formatarComoIntOuFracao(
                            childQuantidade.toDouble()
                        )
                    } $childNome R$ ${"%.2f".format(childValorTotal)}"
                } ?: ""

            result.add(ItensAgrupados(itemFatherString, childItems))
        }

        return result
    }

    /**
     * Justifica uma string para a UI usando SpannableString com LeadingMarginSpan.
     *
     * @param text Texto a ser justificado.
     * @return Spannable com a formatação aplicada.
     */
    fun justificarString(text: String): Spannable {
        val spannableString = SpannableString(text)
        val leadingMarginSpan = LeadingMarginSpan.Standard(0, 0)

        spannableString.setSpan(
            leadingMarginSpan, 0, text.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE
        )
        return spannableString
    }

    /**
     * Verifica se um número float não possui parte decimal (é inteiro).
     *
     * @param number Número float a ser verificado.
     * @return true se não tiver parte decimal, false caso contrário.
     */
    fun naoTemDecimal(number: Float): Boolean {
        return number % 1.0 == 0.0
    }

    /**
     * Formata um número double como inteiro ou fração.
     * Se o número for inteiro, retorna só o inteiro.
     * Se `principal` for true, retorna o número em string diretamente.
     * Caso contrário, aproxima o número em uma fração usando frações contínuas.
     *
     * @param valor Número double a formatar.
     * @param principal Se true, retorna valor como string sem fração.
     * @return String com número inteiro ou fração.
     */
    fun formatarComoIntOuFracao(valor: Double, principal: Boolean = false): String {
        if (valor % 1.0 == 0.0) {
            return valor.toInt().toString()  // Retorna inteiro puro
        } else if (principal) {
            return valor.toString() // Retorna número original como string
        }

        // Aproximação racional usando frações contínuas
        val maxDenominador = 1000
        var a = valor
        var numAnt = 0
        var denAnt = 1
        var num = 1
        var den = 0

        while (true) {
            val inteiro = a.toInt()
            val novoNum = inteiro * num + numAnt
            val novoDen = inteiro * den + denAnt

            if (novoDen > maxDenominador) break

            numAnt = num
            denAnt = den
            num = novoNum
            den = novoDen

            val resto = a - inteiro
            if (resto < 1.0E-10) break  // precisão aceitável

            a = 1.0 / resto
        }

        return "$num/$den"
    }

    /**
     * Calcula o máximo divisor comum (MDC) entre dois inteiros usando algoritmo de Euclides.
     *
     * @param a Primeiro inteiro.
     * @param b Segundo inteiro.
     * @return MDC de `a` e `b`.
     */
    fun mdc(a: Int, b: Int): Int {
        return if (b == 0) a else mdc(b, a % b)
    }
}