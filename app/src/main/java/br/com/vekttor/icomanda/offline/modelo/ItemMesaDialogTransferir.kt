package br.com.vekttor.icomanda.offline.modelo

data class Mesa(
    val id: Int,
    val nome: String,
    val status: StatusMesa = StatusMesa.LIVRE,
    val corHex: String = "",
    val clienteNome: String = ""
)

enum class StatusMesa { LIVRE, OCUPADA }
