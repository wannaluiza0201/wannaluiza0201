package br.com.vekttor.icomanda.offline.dado.dto

data class BotaoDialogo(
    val texto: String,
    val aoClicar: (() -> Unit)? = null
)
