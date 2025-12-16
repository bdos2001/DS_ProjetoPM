package ua.serveo.model

data class PedidoItem(
    val nome: String,
    val quantidade: Int,
    val obs: String,
    val preco: Double,
    val subtotal: Double
)

