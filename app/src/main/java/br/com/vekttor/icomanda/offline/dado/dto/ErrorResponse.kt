package br.com.vekttor.icomanda.offline.dado.dto

data class ErrorResponse(
    val success: Boolean,
    val data: List<String>,
    val errors: ErrorsMsg
)

data class ErrorsMsg (
    val message: String
)