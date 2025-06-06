package br.com.vekttor.icomanda.offline.modelo

import br.com.vekttor.icomanda.offline.dado.dto.ProdutoDadosRes

sealed class ItemListaProduto {
    data class ProdutoItem(val produto: ProdutoDadosRes) : ItemListaProduto()
    data class SubgrupoTitulo(val nome: String) : ItemListaProduto()
}